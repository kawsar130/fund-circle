package com.fundcircle.app.data.datasource.remote

import com.fundcircle.app.data.dto.CircleMemberDto
import com.fundcircle.app.data.dto.FundCircleDto
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.repository.MemberRecordRef
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import java.util.Locale
import javax.inject.Inject

/**
 * Account deletion's writes. They run only online and wait for the server ([await], never the
 * offline queue), and they read from the server, so a stale cache can't misclassify a circle.
 * Each is safe to run again: what is already done is skipped.
 */
class AccountRemoteDataSourceImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val auth: FirebaseAuth
) : AccountRemoteDataSource {

    override suspend fun reauthenticate(idToken: String) {
        val user = auth.currentUser ?: throw FundCircleError.Authorization.SessionExpired
        user.reauthenticate(GoogleAuthProvider.getCredential(idToken, null)).await()
    }

    override suspend fun loadMyCircles(email: String): List<FundCircleDto> =
        firestore.collection(FUNDS)
            .whereArrayContains("memberEmails", email.trim().lowercase(Locale.ROOT))
            .get(Source.SERVER).await()
            .documents
            .mapNotNull { doc -> doc.toObject(FundCircleDto::class.java)?.let { if (it.fundId.isBlank()) it.copy(fundId = doc.id) else it } }

    override suspend fun loadMembers(fundId: String): List<CircleMemberDto> =
        firestore.collection(FUNDS).document(fundId).collection(MEMBERS)
            .get(Source.SERVER).await()
            .documents
            .mapNotNull { doc -> doc.toObject(CircleMemberDto::class.java)?.let { if (it.userId.isBlank()) it.copy(userId = doc.id) else it } }

    // The same writes as Transfer admin role, Leave circle and the admin's mark-Left, so they pass the
    // same rules; but awaited on the server rather than queued, as the whole deletion is.
    override suspend fun handOver(fundId: String, currentAdminDocId: String, newAdminDocId: String, newAdminEmail: String) {
        val fundRef = firestore.collection(FUNDS).document(fundId)
        val now = System.currentTimeMillis()
        val batch = firestore.batch()
        batch.update(fundRef, mapOf("adminId" to newAdminDocId, "adminEmail" to newAdminEmail, UPDATED_AT to now))
        batch.update(fundRef.collection(MEMBERS).document(currentAdminDocId), mapOf("role" to "MEMBER", UPDATED_AT to now))
        batch.update(fundRef.collection(MEMBERS).document(newAdminDocId), mapOf("role" to "ADMIN", UPDATED_AT to now))
        batch.commit().await()
    }

    override suspend fun leaveCircle(fundId: String, memberDocId: String, email: String, memberCountChange: Int) {
        val fundRef = firestore.collection(FUNDS).document(fundId)
        val now = System.currentTimeMillis()
        val emails = listOf(email.trim().lowercase(Locale.ROOT), email.trim()).distinct()
        val batch = firestore.batch()
        batch.update(fundRef.collection(MEMBERS).document(memberDocId), mapOf("status" to MemberStatus.LEFT.name, "lastActiveAt" to now))
        batch.update(
            fundRef,
            buildMap<String, Any> {
                put("memberEmails", FieldValue.arrayRemove(*emails.toTypedArray()))
                if (memberCountChange != 0) put("memberCount", FieldValue.increment(memberCountChange.toLong()))
                put(UPDATED_AT, now)
            }
        )
        CircleCounts.move(firestore, batch, email, fundId, change = -1)
        batch.commit().await()
    }

    override suspend fun cancelInvite(fundId: String, memberDocId: String, email: String) {
        val fundRef = firestore.collection(FUNDS).document(fundId)
        val now = System.currentTimeMillis()
        val stored = email.trim().lowercase(Locale.ROOT)
        val batch = firestore.batch()
        batch.update(fundRef.collection(MEMBERS).document(memberDocId), mapOf("status" to MemberStatus.LEFT.name, "lastActiveAt" to now))
        batch.update(
            fundRef,
            mapOf(
                "memberCount" to FieldValue.increment(MemberStatus.memberCountChange(MemberStatus.PENDING, MemberStatus.LEFT).toLong()),
                "memberEmails" to FieldValue.arrayRemove(stored),
                UPDATED_AT to now
            )
        )
        CircleCounts.move(firestore, batch, stored, fundId, change = -1)
        batch.commit().await()
    }

    override suspend fun deleteOnlyYoursCircle(fundId: String, email: String) {
        val fundRef = firestore.collection(FUNDS).document(fundId)
        if (!fundRef.get(Source.SERVER).await().exists()) return

        // Children first: their rules read the circle, which must still exist.
        val children = mutableListOf<DocumentReference>()
        for (name in listOf(DEPOSITS, EXPENSES, AUDIT_LOGS)) {
            children += fundRef.collection(name).get(Source.SERVER).await().documents.map { it.reference }
        }
        for (member in fundRef.collection(MEMBERS).get(Source.SERVER).await().documents) {
            children += member.reference.collection(KYC).document(IDENTITY)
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
        val memberRef = firestore.collection(FUNDS).document(fundId).collection(MEMBERS).document(memberDocId)
        val now = System.currentTimeMillis()
        memberRef.update(mapOf(NAME to "", PHONE to "", UPDATED_AT to now)).await()

        val kycRef = memberRef.collection(KYC).document(IDENTITY)
        if (kycRef.get(Source.SERVER).await().exists()) {
            kycRef.update(
                mapOf(
                    "nidNumber" to "",
                    "nomineeName" to "",
                    "nomineePhone" to "",
                    "nomineeRelation" to "",
                    "verifiedByAdmin" to false,
                    UPDATED_AT to now
                )
            ).await()
        }
    }

    override suspend fun leaveAsLastAdmin(fundId: String, memberDocId: String, email: String, memberCountChange: Int) {
        val fundRef = firestore.collection(FUNDS).document(fundId)
        val now = System.currentTimeMillis()
        val emails = listOf(email.trim().lowercase(Locale.ROOT), email.trim()).distinct()
        val batch = firestore.batch()
        batch.update(
            fundRef,
            mapOf(
                "memberEmails" to FieldValue.arrayRemove(*emails.toTypedArray()),
                "memberCount" to FieldValue.increment(memberCountChange.toLong()),
                "isLocked" to true,
                "adminId" to "",
                "adminEmail" to "",
                UPDATED_AT to now
            )
        )
        batch.update(
            fundRef.collection(MEMBERS).document(memberDocId),
            mapOf("status" to MemberStatus.LEFT.name, "lastActiveAt" to now)
        )
        CircleCounts.move(firestore, batch, email, fundId, change = -1)
        batch.commit().await()
    }

    override suspend fun findMyMemberRecords(email: String): List<MemberRecordRef> =
        firestore.collectionGroup(MEMBERS)
            .whereEqualTo("email", email.trim().lowercase(Locale.ROOT))
            .get(Source.SERVER).await()
            .documents
            .mapNotNull { doc ->
                val circle = doc.reference.parent.parent ?: return@mapNotNull null
                if (circle.parent.id != FUNDS) return@mapNotNull null
                MemberRecordRef(fundId = circle.id, memberDocId = doc.id)
            }

    override suspend fun deleteProfile(uid: String) {
        val userRef = firestore.collection(USERS).document(uid)
        val batch = firestore.batch()
        userRef.collection(INVITATIONS).get(Source.SERVER).await().documents.forEach { batch.delete(it.reference) }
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
        const val FUNDS = "funds"
        const val MEMBERS = "members"
        const val KYC = "kyc"
        const val IDENTITY = "identity"
        const val DEPOSITS = "deposits"
        const val EXPENSES = "expenses"
        const val AUDIT_LOGS = "audit_logs"
        const val USERS = "users"
        const val INVITATIONS = "invitations"
        const val NAME = "name"
        const val PHONE = "phone"
        const val UPDATED_AT = "updatedAt"
        const val MAX_BATCH_WRITES = 500
    }
}
