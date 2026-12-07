package com.fundcircle.app.data.repository

import com.fundcircle.app.core.common.Clock
import com.fundcircle.app.core.common.IoDispatcher
import com.fundcircle.app.data.datasource.remote.MemberRemoteDataSource
import com.fundcircle.app.data.dto.CircleMemberDto
import com.fundcircle.app.data.dto.toDomain
import com.fundcircle.app.data.dto.toDto
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.MemberKyc
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.normalizedEmail
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.repository.MemberRepository
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MemberRepositoryImpl @Inject constructor(
    private val memberRemoteDataSource: MemberRemoteDataSource,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val clock: Clock = Clock.SYSTEM
) : MemberRepository {

    override fun observeMembers(fundId: String): Flow<List<CircleMember>> =
        memberRemoteDataSource.observeMembers(fundId)
            .map { dtos -> dtos.mapNotNull { runCatching { it.toDomain() }.getOrNull() } }
            .catch { e -> throw e.toDomainError() }
            .flowOn(ioDispatcher)

    override fun observeMember(fundId: String, memberDocId: String): Flow<CircleMember?> =
        memberRemoteDataSource.observeMember(fundId, memberDocId)
            .map { dto -> dto?.let { runCatching { it.toDomain() }.getOrNull() } }
            .catch { e -> throw e.toDomainError() }
            .flowOn(ioDispatcher)

    override suspend fun getMemberKyc(fundId: String, memberDocId: String): Result<MemberKyc> =
        withContext(ioDispatcher) {
            try {
                memberRemoteDataSource.getMemberKyc(fundId, memberDocId).fold(
                    onSuccess = { dto -> Result.success(dto.toDomain()) },
                    onFailure = { e -> Result.failure(e.toDomainError()) }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e.toDomainError())
            }
        }

    override suspend fun updateMemberKyc(fundId: String, kyc: MemberKyc): Result<Unit> =
        withContext(ioDispatcher) {
            try {
                memberRemoteDataSource.updateMemberKyc(fundId, kyc.toDto()).fold(
                    onSuccess = { Result.success(Unit) },
                    onFailure = { e -> Result.failure(e.toDomainError()) }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e.toDomainError())
            }
        }

    override suspend fun inviteMember(
        fundId: String,
        name: String,
        phone: String,
        email: String,
        memberCode: String
    ): Result<Unit> = withContext(ioDispatcher) {
        try {
            val userId = UUID.randomUUID().toString()
            val now = clock.now()
            val memberDto = CircleMemberDto(
                userId = userId,
                memberId = memberCode,
                email = email.normalizedEmail(),
                name = name,
                phone = phone,
                role = MemberRole.MEMBER.name,
                status = MemberStatus.ACTIVE.name,
                totalContributed = 0L,
                joinedAt = now,
                lastActiveAt = now
            )
            memberRemoteDataSource.inviteMember(fundId, memberDto).fold(
                onSuccess = { Result.success(Unit) },
                onFailure = { e -> Result.failure(e.toDomainError()) }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e.toDomainError())
        }
    }

    override suspend fun rejoinMember(
        fundId: String,
        memberDocId: String,
        email: String,
        name: String,
        phone: String,
        emailInCircle: Boolean
    ): Result<Unit> = withContext(ioDispatcher) {
        memberRemoteDataSource.rejoinMember(fundId, memberDocId, email.normalizedEmail(), name, phone, emailInCircle)
            .fold(onSuccess = { Result.success(Unit) }, onFailure = { e -> Result.failure(e.toDomainError()) })
    }

    override suspend fun getCircleCount(email: String): Result<Int> = withContext(ioDispatcher) {
        memberRemoteDataSource.getCircleCount(email.normalizedEmail())
            .fold(onSuccess = { Result.success(it) }, onFailure = { e -> Result.failure(e.toDomainError()) })
    }

    override suspend fun toggleMemberStatus(
        fundId: String,
        memberDocId: String,
        email: String,
        status: MemberStatus,
        memberCountChange: Int,
        circleChange: Int
    ): Result<Unit> = withContext(ioDispatcher) {
        try {
            memberRemoteDataSource.toggleMemberStatus(
                fundId, memberDocId, email.normalizedEmail(), status.name, memberCountChange, circleChange
            ).fold(
                onSuccess = { Result.success(Unit) },
                onFailure = { e -> Result.failure(e.toDomainError()) }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e.toDomainError())
        }
    }

    override suspend fun leaveCircle(
        fundId: String,
        memberDocId: String,
        email: String,
        memberCountChange: Int
    ): Result<Unit> = withContext(ioDispatcher) {
        try {
            memberRemoteDataSource.leaveCircle(fundId, memberDocId, email, memberCountChange).fold(
                onSuccess = { Result.success(Unit) },
                onFailure = { e -> Result.failure(e.toDomainError()) }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Result.failure(e.toDomainError())
        }
    }
}
