package com.fundcircle.app.data.datasource.remote

import com.fundcircle.app.core.common.Clock
import com.fundcircle.app.core.common.WriteRejections
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.WriteKind
import com.fundcircle.app.data.dto.CircleMemberDto
import com.fundcircle.app.data.dto.MemberKycDto
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.normalizedEmail
import com.fundcircle.app.data.datasource.remote.FirestoreSchema.Fund
import com.fundcircle.app.data.datasource.remote.FirestoreSchema.Member
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MemberRemoteDataSourceImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val networkMonitor: NetworkMonitor,
    private val writeRejections: WriteRejections,
    private val clock: Clock = Clock.SYSTEM
) : MemberRemoteDataSource {

    override fun observeMembers(fundId: String): Flow<List<CircleMemberDto>> =
        members(fundId)
            .observeList { it.toCircleMemberDto() }
            .map { members -> members.sortedBy { it.memberId } }

    override fun observeMember(fundId: String, userId: String): Flow<CircleMemberDto?> = callbackFlow {
        val memberDocRef = members(fundId).document(userId)

        val registration = memberDocRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                trySend(snapshot.toCircleMemberDto())
            } else {
                // Fallback check by sequential memberId (e.g. "FC-002")
                members(fundId)
                    .whereEqualTo(Member.MEMBER_ID, userId)
                    .limit(1)
                    .get()
                    .addOnSuccessListener { querySnapshot ->
                        val found = querySnapshot.documents.firstOrNull()?.toCircleMemberDto()
                        trySend(found)
                    }
                    .addOnFailureListener {
                        trySend(null)
                    }
            }
        }

        awaitClose {
            registration.remove()
        }
    }

    override suspend fun getMemberKyc(fundId: String, userId: String): Result<MemberKycDto> = try {
        val snapshot = firestore.collection(FirestoreSchema.FUNDS)
            .document(fundId)
            .collection(FirestoreSchema.MEMBERS)
            .document(userId)
            .collection(FirestoreSchema.KYC)
            .document(FirestoreSchema.KYC_IDENTITY)
            .get()
            .await()

        val kycDto = if (snapshot.exists()) {
            snapshot.toObject(MemberKycDto::class.java)?.let { it.copy(userId = it.userId.ifBlank { userId }) }
                ?: MemberKycDto(userId = userId)
        } else {
            MemberKycDto(userId = userId)
        }
        Result.success(kycDto)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    override suspend fun updateMemberKyc(fundId: String, kyc: MemberKycDto): Result<Unit> = try {
        firestore.collection(FirestoreSchema.FUNDS)
            .document(fundId)
            .collection(FirestoreSchema.MEMBERS)
            .document(kyc.userId)
            .collection(FirestoreSchema.KYC)
            .document(FirestoreSchema.KYC_IDENTITY)
            .set(kyc, SetOptions.merge())
            .awaitSyncOrQueue(networkMonitor, writeRejections, WriteKind.MY_DETAILS)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    override suspend fun inviteMember(fundId: String, member: CircleMemberDto): Result<Unit> = try {
        val batch = firestore.batch()
        val fundRef = firestore.collection(FirestoreSchema.FUNDS).document(fundId)
        val memberRef = fundRef.collection(FirestoreSchema.MEMBERS).document(member.userId)

        batch.set(memberRef, member)
        batch.update(
            fundRef,
            mapOf(
                Fund.MEMBER_COUNT to FieldValue.increment(1),
                Fund.MEMBER_EMAILS to FieldValue.arrayUnion(member.email),
                // Someone else is on the circle now: it is shared for good (rules require it).
                Fund.HAD_OTHER_MEMBERS to true,
                Fund.UPDATED_AT to clock.now()
            )
        )

        CircleCounts.move(firestore, batch, member.email, fundId, change = 1)

        batch.commit().awaitSyncOrQueue(networkMonitor, writeRejections, WriteKind.NEW_MEMBER)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    override suspend fun rejoinMember(
        fundId: String,
        memberDocId: String,
        email: String,
        name: String,
        phone: String,
        emailInCircle: Boolean
    ): Result<Unit> = try {
        val batch = firestore.batch()
        val fundRef = firestore.collection(FirestoreSchema.FUNDS).document(fundId)
        val memberRef = fundRef.collection(FirestoreSchema.MEMBERS).document(memberDocId)
        val now = clock.now()

        batch.update(
            memberRef,
            mapOf(
                Member.STATUS to MemberStatus.ACTIVE.name,
                Member.NAME to name,
                Member.PHONE to phone,
                Member.LAST_ACTIVE_AT to now
            )
        )
        val fundUpdate = buildMap<String, Any> {
            put(Fund.MEMBER_COUNT, FieldValue.increment(1))
            if (!emailInCircle) {
                put(Fund.MEMBER_EMAILS, FieldValue.arrayUnion(email))
                put(Fund.HAD_OTHER_MEMBERS, true)
            }
            put(Fund.UPDATED_AT, now)
        }
        batch.update(fundRef, fundUpdate)
        if (!emailInCircle) CircleCounts.move(firestore, batch, email, fundId, change = 1)

        batch.commit().awaitSyncOrQueue(networkMonitor, writeRejections, WriteKind.NEW_MEMBER)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    override suspend fun getCircleCount(email: String): Result<Int> = try {
        val snapshot = CircleCounts.ref(firestore, email).get().await()
        Result.success(if (snapshot.exists()) snapshot.getLong(FirestoreSchema.CircleCount.COUNT)?.toInt() ?: 0 else 0)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    override suspend fun toggleMemberStatus(
        fundId: String,
        userId: String,
        email: String,
        status: String,
        memberCountChange: Int,
        circleChange: Int
    ): Result<Unit> = try {
        val batch = firestore.batch()
        val fundRef = firestore.collection(FirestoreSchema.FUNDS).document(fundId)
        val memberRef = fundRef.collection(FirestoreSchema.MEMBERS).document(userId)
        val now = clock.now()
        val storedEmail = email.normalizedEmail()

        batch.update(
            memberRef,
            mapOf(
                Member.STATUS to status,
                Member.LAST_ACTIVE_AT to now
            )
        )
        // Your circles shows memberCount, and memberEmails decides who can open the circle and
        // whose five it counts toward, so both move with the status in the same write.
        if (memberCountChange != 0 || circleChange != 0) {
            val fundUpdate = buildMap<String, Any> {
                if (memberCountChange != 0) put(Fund.MEMBER_COUNT, FieldValue.increment(memberCountChange.toLong()))
                if (circleChange < 0) put(Fund.MEMBER_EMAILS, FieldValue.arrayRemove(storedEmail))
                if (circleChange > 0) {
                    put(Fund.MEMBER_EMAILS, FieldValue.arrayUnion(storedEmail))
                    put(Fund.HAD_OTHER_MEMBERS, true)
                }
                put(Fund.UPDATED_AT, now)
            }
            batch.update(fundRef, fundUpdate)
        }
        if (circleChange != 0) CircleCounts.move(firestore, batch, storedEmail, fundId, change = circleChange.toLong())

        batch.commit().awaitSyncOrQueue(networkMonitor, writeRejections, WriteKind.MEMBER_STATUS)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    /**
     * Ends the signed-in member's membership in one batch. Their member document stays, marked
     * LEFT, so the record keeps their history (Invariant 4); their email comes off `memberEmails`,
     * which Your circles, the five-circle limit and read access all go by (Invariant 3), and
     * memberCount, which Your circles shows, moves by [memberCountChange].
     * Rules see every write in a batch against the state before it, so the member still has
     * access while both writes are checked.
     */
    override suspend fun leaveCircle(
        fundId: String,
        memberDocId: String,
        email: String,
        memberCountChange: Int
    ): Result<Unit> = try {
        val batch = firestore.batch()
        MembershipWrites.leave(firestore, batch, fundId, memberDocId, email, memberCountChange, now = clock.now())
        batch.commit().awaitSyncOrQueue(networkMonitor, writeRejections, WriteKind.LEAVE)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    private fun members(fundId: String) =
        firestore.collection(FirestoreSchema.FUNDS).document(fundId).collection(FirestoreSchema.MEMBERS)

    /** The stored userId wins; older documents without it take the document ID. */
    private fun DocumentSnapshot.toCircleMemberDto(): CircleMemberDto? =
        toObject(CircleMemberDto::class.java)?.let { dto -> dto.copy(userId = dto.userId.ifBlank { id }) }
}
