package com.fundcircle.app.domain.usecase

import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.repository.MemberRepository
import com.fundcircle.app.testutil.aCircle
import com.fundcircle.app.testutil.aMember
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class LeaveCircleUseCaseTest {

    private val memberRepository: MemberRepository = mockk(relaxed = true)
    private val authRepository: AuthRepository = mockk(relaxed = true)
    private lateinit var useCase: LeaveCircleUseCase

    private val sampleCircle = aCircle(
        id = "fund-101",
        name = "Green Valley Syndicate",
        currency = Currency.BDT,
        description = null,
        adminId = "user-admin-1",
        adminEmail = "admin@fundcircle.app",
        memberEmails = listOf("admin@fundcircle.app", "member@fundcircle.app"),
        memberCount = 2,
        totalDeposits = 500000L,
        totalExpenses = 20000L,
        recordedBalance = 480000L,
        isLocked = false,
        createdAt = 1700000000000L
    )

    private val adminMember = aMember(
        memberDocId = "user-admin-1",
        memberCode = "FC-001",
        email = "admin@fundcircle.app",
        name = "Admin",
        role = MemberRole.ADMIN,
        status = MemberStatus.ACTIVE,
        totalContributed = 0L,
        joinedAt = 1L,
        lastActiveAt = 1L
    )

    private val member = adminMember.copy(
        memberDocId = "user-member-2",
        memberCode = "FC-002",
        email = "member@fundcircle.app",
        name = "Member",
        role = MemberRole.MEMBER
    )

    @Before
    fun setUp() {
        useCase = LeaveCircleUseCase(memberRepository, ForgetActiveCircleUseCase(authRepository))
    }

    @Test
    fun `active admin cannot leave circle without transferring ownership`() = runTest {
        val result = useCase(fundId = "fund-101", member = adminMember, circle = sampleCircle)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isEqualTo(FundCircleError.Business.AdminMustHandOver)
        coVerify(exactly = 0) { memberRepository.leaveCircle(any(), any(), any(), any()) }
    }

    @Test
    fun `admin known by email whose member document has a generated id cannot leave`() = runTest {
        // The rules treat the adminEmail holder as admin whatever their document ID, so the
        // use case must stop them too instead of sending a write the server will refuse.
        val generatedIdAdmin = adminMember.copy(memberDocId = "invite-uuid-7")

        val result = useCase(fundId = "fund-101", member = generatedIdAdmin, circle = sampleCircle)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isEqualTo(FundCircleError.Business.AdminMustHandOver)
        coVerify(exactly = 0) { memberRepository.leaveCircle(any(), any(), any(), any()) }
    }

    @Test
    fun `blank member id fails as unexpected`() = runTest {
        val result = useCase(fundId = "fund-101", member = member.copy(memberDocId = ""), circle = sampleCircle)

        assertThat(result.isFailure).isTrue()
        assertThat(result.exceptionOrNull()).isInstanceOf(FundCircleError.Unexpected::class.java)
        coVerify(exactly = 0) { memberRepository.leaveCircle(any(), any(), any(), any()) }
    }

    @Test
    fun `member leaves through their member document and email, one off the member count`() = runTest {
        coEvery {
            memberRepository.leaveCircle("fund-101", "user-member-2", "member@fundcircle.app", -1)
        } returns Result.success(Unit)

        val result = useCase(fundId = "fund-101", member = member, circle = sampleCircle)

        assertThat(result.isSuccess).isTrue()
        coVerify(exactly = 1) {
            memberRepository.leaveCircle("fund-101", "user-member-2", "member@fundcircle.app", -1)
        }
        // Leaving is not a status toggle any more: it also ends access to the circle.
        coVerify(exactly = 0) { memberRepository.toggleMemberStatus(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `a deactivated member who leaves was already off the count`() = runTest {
        coEvery { memberRepository.leaveCircle(any(), any(), any(), any()) } returns Result.success(Unit)

        useCase(fundId = "fund-101", member = member.copy(status = MemberStatus.INACTIVE), circle = sampleCircle)

        coVerify(exactly = 1) {
            memberRepository.leaveCircle("fund-101", "user-member-2", "member@fundcircle.app", 0)
        }
    }

    @Test
    fun `after leaving, the app stops reopening the circle at launch`() = runTest {
        coEvery { memberRepository.leaveCircle(any(), any(), any(), any()) } returns Result.success(Unit)

        useCase(fundId = "fund-101", member = member, circle = sampleCircle)

        coVerify(exactly = 1) { authRepository.forgetActiveCircle("fund-101") }
    }

    @Test
    fun `a leave that fails keeps the circle remembered`() = runTest {
        coEvery { memberRepository.leaveCircle(any(), any(), any(), any()) } returns
            Result.failure(FundCircleError.Authorization.NotAuthorized)

        val result = useCase(fundId = "fund-101", member = member, circle = sampleCircle)

        assertThat(result.isFailure).isTrue()
        coVerify(exactly = 0) { authRepository.forgetActiveCircle(any()) }
    }
}
