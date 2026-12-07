package com.fundcircle.app.data.datasource.remote

import com.fundcircle.app.core.common.Clock
import com.fundcircle.app.core.common.WriteRejections
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.WriteKind
import com.fundcircle.app.data.dto.FundCircleDto
import com.fundcircle.app.data.dto.CircleMemberDto
import com.fundcircle.app.data.datasource.remote.FirestoreSchema.Fund
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FundRemoteDataSourceImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val networkMonitor: NetworkMonitor,
    private val writeRejections: WriteRejections,
    private val clock: Clock = Clock.SYSTEM
) : FundRemoteDataSource {

    override fun observeUserCircles(userEmail: String): Flow<List<FundCircleDto>> =
        firestore.collection(FirestoreSchema.FUNDS)
            .whereArrayContains(Fund.MEMBER_EMAILS, userEmail)
            .observeList { it.toFundCircleDto() }

    override fun observeCircle(fundId: String): Flow<FundCircleDto?> =
        firestore.collection(FirestoreSchema.FUNDS).document(fundId)
            .observeDocument { it?.toFundCircleDto() }

    private fun DocumentSnapshot.toFundCircleDto(): FundCircleDto? =
        toObject(FundCircleDto::class.java)?.let { dto -> dto.copy(fundId = dto.fundId.ifBlank { id }) }

    override suspend fun createCircle(
        fundCircle: FundCircleDto,
        adminMember: CircleMemberDto
    ): Result<Unit> = try {
        val batch = firestore.batch()
        val fundRef = firestore.collection(FirestoreSchema.FUNDS).document(fundCircle.fundId)
        val memberRef = fundRef.collection(FirestoreSchema.MEMBERS).document(adminMember.userId)
        val userRef = firestore.collection(FirestoreSchema.USERS).document(adminMember.userId)

        batch.set(fundRef, fundCircle)
        batch.set(memberRef, adminMember)
        batch.set(userRef, mapOf(FirestoreSchema.User.CREATED_CIRCLE_COUNT to FieldValue.increment(1)), SetOptions.merge())
        CircleCounts.move(firestore, batch, adminMember.email, fundCircle.fundId, change = 1)

        batch.commit().awaitSyncOrQueue(networkMonitor, writeRejections, WriteKind.NEW_CIRCLE)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    override suspend fun toggleCircleLock(fundId: String, isLocked: Boolean): Result<Unit> = try {
        firestore.collection(FirestoreSchema.FUNDS)
            .document(fundId)
            .update(
                mapOf(
                    Fund.IS_LOCKED to isLocked,
                    Fund.UPDATED_AT to clock.now()
                )
            ).awaitSyncOrQueue(networkMonitor, writeRejections, WriteKind.LOCK)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    override suspend fun transferAdminRole(
        fundId: String,
        currentAdminUserId: String,
        newAdminUserId: String,
        newAdminEmail: String
    ): Result<Unit> = try {
        val batch = firestore.batch()
        MembershipWrites.handOver(
            firestore, batch, fundId,
            currentAdminDocId = currentAdminUserId,
            newAdminDocId = newAdminUserId,
            newAdminEmail = newAdminEmail,
            now = clock.now()
        )
        batch.commit().awaitSyncOrQueue(networkMonitor, writeRejections, WriteKind.ADMIN_TRANSFER)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }
}
