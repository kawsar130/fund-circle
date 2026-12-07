package com.fundcircle.app.data.datasource.remote

import com.fundcircle.app.core.common.Clock
import com.fundcircle.app.data.datasource.remote.FirestoreSchema.Fund
import com.fundcircle.app.data.datasource.remote.FirestoreSchema.Kyc
import com.fundcircle.app.data.datasource.remote.FirestoreSchema.Member
import com.fundcircle.app.data.dto.CircleMemberDto
import com.fundcircle.app.data.dto.FundCircleDto
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.normalizedEmail
import com.fundcircle.app.domain.repository.MemberRecordRef
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * Account deletion's writes. They run only online and wait for the server ([await], never the
 * offline queue), and they read from the server, so a stale cache can't misclassify a circle.
 * Each is safe to run again: what is already done is skipped.
 */
class AccountRemoteDataSourceImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val clock: Clock = Clock.SYSTEM
) : AccountRemoteDataSource {

    override suspend fun reauthenticate(idToken: String) {
        val user = auth.currentUser ?: throw FundCircleError.Authorization.SessionExpired
        user.reauthenticate(GoogleAuthProvider.getCredential(idToken, null)).await()
    }

    override suspend fun loadMyCircles(email: String): List<FundCircleDto> =
        firestore.collection(FirestoreSchema.FUNDS)
            .whereArrayContains(Fund.MEMBER_EMAILS, email.normalizedEmail())
            .get(Source.SERVER).await()
            .documents
            .mapNotNull { doc -> doc.toObject(FundCircleDto::class.java)?.let { if (it.fundId.isBlank()) it.copy(fundId = doc.id) else it } }

    override suspend fun loadMembers(fundId: String): List<CircleMemberDto> =
        firestore.collection(FirestoreSchema.FUNDS).document(fundId).collection(FirestoreSchema.MEMBERS)
            .get(Source.SERVER).await()
            .documents
            .mapNotNull { doc -> doc.toObject(CircleMemberDto::class.java)?.let { if (it.userId.isBlank()) it.copy(userId = doc.id) else it } }

    // The same writes as Transfer admin role, Leave circle and the admin's mark-Left, so they pass the
    // same rules; but awaited on the server rather than queued, as the whole deletion is.
    override suspend fun handOver(fundId: String, currentAdminDocId: String, newAdminDocId: String, newAdminEmail: String) {
        val batch = firestore.batch()
        MembershipWrites.handOver(firestore, batch, fundId, currentAdminDocId, newAdminDocId, newAdminEmail, now = clock.now())
        batch.commit().await()
    }

    override suspend fun leaveCircle(fundId: String, memberDocId: String, email: String, memberCountChange: Int) {
        val batch = firestore.batch()
        MembershipWrites.leave(firestore, batch, fundId, memberDocId, email, memberCountChange, now = clock.now())
        batch.commit().await()
    }

    override suspend fun cancelInvite(fundId: String, memberDocId: String, email: String) {
        val fundRef = firestore.collection(FirestoreSchema.FUNDS).document(fundId)
        val now = clock.now()
        val stored = email.normalizedEmail()
        val batch = firestore.batch()
        batch.update(fundRef.collection(FirestoreSchema.MEMBERS).document(memberDocId), mapOf(Member.STATUS to MemberStatus.LEFT.name, Member.LAST_ACTIVE_AT to now))
        batch.update(
            fundRef,
            mapOf(
                Fund.MEMBER_COUNT to FieldValue.increment(MemberStatus.memberCountChange(MemberStatus.PENDING, MemberStatus.LEFT).toLong()),
                Fund.MEMBER_EMAILS to FieldValue.arrayRemove(stored),
                Fund.UPDATED_AT to now
            )
        )
        CircleCounts.move(firestore, batch, stored, fundId, change = -1)
        batch.commit().await()
    }

    override suspend fun deleteOnlyYoursCircle(fundId: String, email: String) {
        val fundRef = firestore.collection(FirestoreSchema.FUNDS).document(fundId)
        if (!fundRef.get(Source.SERVER).await().exists()) return

        // Children first: their rules read the circle, which must still exist.
        val children = mutableListOf<DocumentReference>()
        for (name in listOf(FirestoreSchema.DEPOSITS, FirestoreSchema.EXPENSES, FirestoreSchema.AUDIT_LOGS)) {
            children += fundRef.collection(name).get(Source.SERVER).await().documents.map { it.reference }
        }
        for (member in fundRef.collection(FirestoreSchema.MEMBERS).get(Source.SERVER).await().documents) {
            children += member.reference.collection(FirestoreSchema.KYC).document(FirestoreSchema.KYC_IDENTITY)
            children += member.reference
        }
        children.chunked(MAX_BATCH_WRITES).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach(batch::delete)
            batch.commit().await()
        }

        // Then the circle, with the person's count in the same write (the rules require both).
        val batch = firestore.batch()
        batch.delete(fundRef)
        CircleCounts.move(firestore, batch, email, fundId, change = -1)
        batch.commit().await()
    }

    override suspend fun eraseMyDetails(fundId: String, memberDocId: String) {
        val memberRef = firestore.collection(FirestoreSchema.FUNDS).document(fundId).collection(FirestoreSchema.MEMBERS).document(memberDocId)
        val now = clock.now()
        memberRef.update(mapOf(Member.NAME to "", Member.PHONE to "", Member.UPDATED_AT to now)).await()

        val kycRef = memberRef.collection(FirestoreSchema.KYC).document(FirestoreSchema.KYC_IDENTITY)
        if (kycRef.get(Source.SERVER).await().exists()) {
            kycRef.update(
                mapOf(
                    Kyc.NID_NUMBER to "",
                    Kyc.NOMINEE_NAME to "",
                    Kyc.NOMINEE_PHONE to "",
                    Kyc.NOMINEE_RELATION to "",
                    Kyc.VERIFIED_BY_ADMIN to false,
                    Kyc.UPDATED_AT to now
                )
            ).await()
        }
    }

    override suspend fun leaveAsLastAdmin(fundId: String, memberDocId: String, email: String, memberCountChange: Int) {
        val fundRef = firestore.collection(FirestoreSchema.FUNDS).document(fundId)
        val now = clock.now()
        val emails = listOf(email.normalizedEmail(), email.trim()).distinct()
        val batch = firestore.batch()
        batch.update(
            fundRef,
            mapOf(
                Fund.MEMBER_EMAILS to FieldValue.arrayRemove(*emails.toTypedArray()),
                Fund.MEMBER_COUNT to FieldValue.increment(memberCountChange.toLong()),
                Fund.IS_LOCKED to true,
                Fund.ADMIN_ID to "",
                Fund.ADMIN_EMAIL to "",
                Fund.UPDATED_AT to now
            )
        )
        batch.update(
            fundRef.collection(FirestoreSchema.MEMBERS).document(memberDocId),
            mapOf(Member.STATUS to MemberStatus.LEFT.name, Member.LAST_ACTIVE_AT to now)
        )
        CircleCounts.move(firestore, batch, email, fundId, change = -1)
        batch.commit().await()
    }

    override suspend fun findMyMemberRecords(email: String): List<MemberRecordRef> =
        firestore.collectionGroup(FirestoreSchema.MEMBERS)
            .whereEqualTo(Member.EMAIL, email.normalizedEmail())
            .get(Source.SERVER).await()
            .documents
            .mapNotNull { doc ->
                val circle = doc.reference.parent.parent ?: return@mapNotNull null
                if (circle.parent.id != FirestoreSchema.FUNDS) return@mapNotNull null
                MemberRecordRef(fundId = circle.id, memberDocId = doc.id)
            }

    override suspend fun deleteProfile(uid: String) {
        val userRef = firestore.collection(FirestoreSchema.USERS).document(uid)
        val batch = firestore.batch()
        userRef.collection(FirestoreSchema.INVITATIONS).get(Source.SERVER).await().documents.forEach { batch.delete(it.reference) }
        batch.delete(userRef)
        batch.commit().await()
    }

    override suspend fun deleteCircleCount(email: String) {
        val countRef = CircleCounts.ref(firestore, email)
        // The rules check the stored count is zero, so a missing document can't be deleted: skip it.
        if (!countRef.get(Source.SERVER).await().exists()) return
        countRef.delete().await()
    }

    override suspend fun deleteSignInAccount() {
        auth.currentUser?.delete()?.await()
    }

    private companion object {
        /** Firestore's limit on writes in one batch. */
        const val MAX_BATCH_WRITES = 500
    }
}
