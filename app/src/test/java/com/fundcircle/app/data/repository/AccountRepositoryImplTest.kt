package com.fundcircle.app.data.repository

import com.fundcircle.app.data.datasource.remote.AccountRemoteDataSource
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.repository.MemberRecordRef
import com.google.common.truth.Truth.assertThat
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountRepositoryImplTest {

    private val remote: AccountRemoteDataSource = mockk()
    private val repository = AccountRepositoryImpl(remote, UnconfinedTestDispatcher())

    @Test
    fun deleteSignInAccount_mapsRecentLogin_toRecentSignInRequired() = runTest {
        coEvery { remote.deleteSignInAccount() } throws FirebaseAuthRecentLoginRequiredException("ERROR_REQUIRES_RECENT_LOGIN", "old")

        val result = repository.deleteSignInAccount()

        assertThat(result.exceptionOrNull()).isEqualTo(FundCircleError.Authorization.RecentSignInRequired)
    }

    @Test
    fun eachMethod_wrapsFailures_inResult() = runTest {
        val boom = IllegalStateException("boom")
        val record = MemberRecordRef("f1", "m1")
        coEvery { remote.reauthenticate(any()) } throws boom
        coEvery { remote.deleteOnlyYoursCircle(any(), any()) } throws boom
        coEvery { remote.eraseMyDetails(any(), any()) } throws boom
        coEvery { remote.leaveAsLastAdmin(any(), any(), any(), any()) } throws boom
        coEvery { remote.findMyMemberRecords(any()) } throws boom
        coEvery { remote.deleteProfile(any()) } throws boom
        coEvery { remote.deleteCircleCount(any()) } throws boom
        coEvery { remote.deleteSignInAccount() } throws boom
        coEvery { remote.loadMyCircles(any()) } throws boom
        coEvery { remote.loadMembers(any()) } throws boom
        coEvery { remote.handOver(any(), any(), any(), any()) } throws boom
        coEvery { remote.leaveCircle(any(), any(), any(), any()) } throws boom
        coEvery { remote.cancelInvite(any(), any(), any()) } throws boom

        val results = listOf(
            repository.reauthenticate("token"),
            repository.deleteOnlyYoursCircle("f1", "me@x.com"),
            repository.eraseMyDetails(record),
            repository.leaveAsLastAdmin("f1", "m1", "me@x.com", -1),
            repository.findMyMemberRecords("me@x.com"),
            repository.deleteProfile("uid"),
            repository.deleteCircleCount("me@x.com"),
            repository.deleteSignInAccount(),
            repository.loadMyCircles("me@x.com"),
            repository.loadMembers("f1"),
            repository.handOver("f1", "me", "n", "n@x.com"),
            repository.leaveCircle("f1", "me", "me@x.com", -1),
            repository.cancelInvite("f1", "inv", "inv@x.com")
        )

        results.forEach { assertThat(it.exceptionOrNull()).isEqualTo(boom) }
    }

    @Test
    fun reauthenticate_withAnotherGoogleAccount_isWrongAccount() = runTest {
        coEvery { remote.reauthenticate(any()) } throws FirebaseAuthInvalidUserException("ERROR_USER_MISMATCH", "different user")

        val result = repository.reauthenticate("token")

        assertThat(result.exceptionOrNull()).isEqualTo(FundCircleError.Authorization.WrongAccount)
    }
}
