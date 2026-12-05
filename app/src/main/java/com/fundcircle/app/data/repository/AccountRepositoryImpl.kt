package com.fundcircle.app.data.repository

import com.fundcircle.app.core.common.IoDispatcher
import com.fundcircle.app.data.datasource.remote.AccountRemoteDataSource
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.repository.AccountRepository
import com.fundcircle.app.domain.repository.MemberRecordRef
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

@Singleton
class AccountRepositoryImpl @Inject constructor(
    private val remote: AccountRemoteDataSource,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : AccountRepository {

    override suspend fun reauthenticate(idToken: String) = attempt { remote.reauthenticate(idToken) }

    override suspend fun deleteOnlyYoursCircle(fundId: String, email: String) = attempt { remote.deleteOnlyYoursCircle(fundId, email) }

    override suspend fun eraseMyDetails(record: MemberRecordRef) = attempt { remote.eraseMyDetails(record.fundId, record.memberDocId) }

    override suspend fun leaveAsLastAdmin(fundId: String, memberDocId: String, email: String, memberCountChange: Int) =
        attempt { remote.leaveAsLastAdmin(fundId, memberDocId, email, memberCountChange) }

    override suspend fun findMyMemberRecords(email: String) = attempt { remote.findMyMemberRecords(email) }

    override suspend fun deleteProfile(uid: String) = attempt { remote.deleteProfile(uid) }

    override suspend fun deleteCircleCount(email: String) = attempt { remote.deleteCircleCount(email) }

    override suspend fun deleteSignInAccount() = attempt { remote.deleteSignInAccount() }

    private suspend fun <T> attempt(block: suspend () -> T): Result<T> = withContext(ioDispatcher) {
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            Result.failure(FundCircleError.Authorization.RecentSignInRequired)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
