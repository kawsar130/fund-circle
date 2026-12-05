package com.fundcircle.app.data.datasource.remote

import com.fundcircle.app.core.common.WriteRejections
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.WriteKind
import com.fundcircle.app.data.dto.CircleMemberDto
import com.fundcircle.app.data.dto.MemberKycDto
import com.fundcircle.app.domain.model.MemberStatus
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MemberRemoteDataSourceImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val networkMonitor: NetworkMonitor,
    private val writeRejections: WriteRejections
) : MemberRemoteDataSource {

    override fun observeMembers(fundId: String): Flow<List<CircleMemberDto>> = callbackFlow {
        val registration = firestore.collection(COLLECTION_FUNDS)
            .document(fundId)
            .collection(COLLECTION_MEMBERS)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val members = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(CircleMemberDto::class.java)?.let { dto ->
                        dto.copy(
                            userId = if (dto.userId.isBlank()) doc.id else dto.userId
                        )
                    }
                }.orEmpty().sortedBy { it.memberId }
                trySend(members)
            }

        awaitClose {
            registration.remove()
        }
    }

    override fun observeMember(fundId: String, userId: String): Flow<CircleMemberDto?> = callbackFlow {
        val memberDocRef = firestore.collection(COLLECTION_FUNDS)
            .document(fundId)
            .collection(COLLECTION_MEMBERS)
            .document(userId)

        val registration = memberDocRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                val dto = snapshot.toObject(CircleMemberDto::class.java)?.let {
                    it.copy(userId = if (it.userId.isBlank()) snapshot.id else it.userId)
                }
                trySend(dto)
            } else {
                // Fallback check by sequential memberId (e.g. "FC-002")
                firestore.collection(COLLECTION_FUNDS)
                    .document(fundId)
                    .collection(COLLECTION_MEMBERS)
                    .whereEqualTo("memberId", userId)
                    .limit(1)
                    .get()
                    .addOnSuccessListener { querySnapshot ->
                        val found = querySnapshot.documents.firstOrNull()?.let { doc ->
                            doc.toObject(CircleMemberDto::class.java)?.let {
                                it.copy(userId = if (it.userId.isBlank()) doc.id else it.userId)
                            }
                        }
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
        val snapshot = firestore.collection(COLLECTION_FUNDS)
            .document(fundId)
            .collection(COLLECTION_MEMBERS)
            .document(userId)
            .collection(COLLECTION_KYC)
            .document(DOCUMENT_IDENTITY)
            .get()
            .await()

        val kycDto = if (snapshot.exists()) {
            snapshot.toObject(MemberKycDto::class.java)?.copy(
                userId = if (snapshot.getString("userId").isNullOrBlank()) userId else snapshot.getString("userId") ?: userId
            ) ?: MemberKycDto(userId = userId)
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
        firestore.collection(COLLECTION_FUNDS)
            .document(fundId)
            .collection(COLLECTION_MEMBERS)
            .document(kyc.userId)
            .collection(COLLECTION_KYC)
            .document(DOCUMENT_IDENTITY)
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
        val fundRef = firestore.collection(COLLECTION_FUNDS).document(fundId)
        val memberRef = fundRef.collection(COLLECTION_MEMBERS).document(member.userId)

        batch.set(memberRef, member)
        batch.update(
            fundRef,
            mapOf(
                FIELD_MEMBER_COUNT to FieldValue.increment(1),
                FIELD_MEMBER_EMAILS to FieldValue.arrayUnion(member.email),
                // Someone else is on the circle now: it is shared for good (rules require it).
                FIELD_HAD_OTHER_MEMBERS to true,
                FIELD_UPDATED_AT to System.currentTimeMillis()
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
        val fundRef = firestore.collection(COLLECTION_FUNDS).document(fundId)
        val memberRef = fundRef.collection(COLLECTION_MEMBERS).document(memberDocId)
        val now = System.currentTimeMillis()

        batch.update(
            memberRef,
            mapOf(
                FIELD_STATUS to MemberStatus.ACTIVE.name,
                FIELD_NAME to name,
                FIELD_PHONE to phone,
                FIELD_LAST_ACTIVE_AT to now
            )
        )
        val fundUpdate = buildMap<String, Any> {
            put(FIELD_MEMBER_COUNT, FieldValue.increment(1))
            if (!emailInCircle) {
                put(FIELD_MEMBER_EMAILS, FieldValue.arrayUnion(email))
                put(FIELD_HAD_OTHER_MEMBERS, true)
            }
            put(FIELD_UPDATED_AT, now)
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
        Result.success(if (snapshot.exists()) snapshot.getLong(CircleCounts.FIELD_COUNT)?.toInt() ?: 0 else 0)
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
        val fundRef = firestore.collection(COLLECTION_FUNDS).document(fundId)
        val memberRef = fundRef.collection(COLLECTION_MEMBERS).document(userId)
        val now = System.currentTimeMillis()
        val storedEmail = email.trim().lowercase()

        batch.update(
            memberRef,
            mapOf(
                FIELD_STATUS to status,
                FIELD_LAST_ACTIVE_AT to now
            )
        )
        // Your circles shows memberCount, and memberEmails decides who can open the circle and
        // whose five it counts toward, so both move with the status in the same write.
        if (memberCountChange != 0 || circleChange != 0) {
            val fundUpdate = buildMap<String, Any> {
                if (memberCountChange != 0) put(FIELD_MEMBER_COUNT, FieldValue.increment(memberCountChange.toLong()))
                if (circleChange < 0) put(FIELD_MEMBER_EMAILS, FieldValue.arrayRemove(storedEmail))
                if (circleChange > 0) {
                    put(FIELD_MEMBER_EMAILS, FieldValue.arrayUnion(storedEmail))
                    put(FIELD_HAD_OTHER_MEMBERS, true)
                }
                put(FIELD_UPDATED_AT, now)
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
        val fundRef = firestore.collection(COLLECTION_FUNDS).document(fundId)
        val memberRef = fundRef.collection(COLLECTION_MEMBERS).document(memberDocId)
        val now = System.currentTimeMillis()
        // memberEmails holds lower-cased emails; remove the stored form and the given one.
        val emails = listOf(email.trim().lowercase(), email.trim()).distinct()

        batch.update(
            memberRef,
            mapOf(
                FIELD_STATUS to MemberStatus.LEFT.name,
                FIELD_LAST_ACTIVE_AT to now
            )
        )
        val fundUpdate = buildMap<String, Any> {
            put(FIELD_MEMBER_EMAILS, FieldValue.arrayRemove(*emails.toTypedArray()))
            if (memberCountChange != 0) put(FIELD_MEMBER_COUNT, FieldValue.increment(memberCountChange.toLong()))
            put(FIELD_UPDATED_AT, now)
        }
        batch.update(fundRef, fundUpdate)
        CircleCounts.move(firestore, batch, email, fundId, change = -1)

        batch.commit().awaitSyncOrQueue(networkMonitor, writeRejections, WriteKind.LEAVE)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    companion object {
        private const val COLLECTION_FUNDS = "funds"
        private const val COLLECTION_MEMBERS = "members"
        private const val COLLECTION_KYC = "kyc"
        private const val DOCUMENT_IDENTITY = "identity"

        private const val FIELD_MEMBER_COUNT = "memberCount"
        private const val FIELD_MEMBER_EMAILS = "memberEmails"
        private const val FIELD_HAD_OTHER_MEMBERS = "hadOtherMembers"
        private const val FIELD_UPDATED_AT = "updatedAt"
        private const val FIELD_STATUS = "status"
        private const val FIELD_LAST_ACTIVE_AT = "lastActiveAt"
        private const val FIELD_NAME = "name"
        private const val FIELD_PHONE = "phone"
    }
}
