package com.fundcircle.app.domain.usecase

import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.MemberKyc
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.repository.FundRepository
import com.fundcircle.app.domain.repository.MemberRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test

class MemberUseCasesTest {

    private val memberRepository: MemberRepository = mockk(relaxed = true)
    private val fundRepository: FundRepository = mockk(relaxed = true)
    private val fundId = "fund-test-101"
    private val userId = "usr-1"

    private lateinit var observeMemberUseCase: ObserveMemberUseCase
    private lateinit var observeCircleMembersUseCase: ObserveCircleMembersUseCase
    private lateinit var getMemberKycUseCase: GetMemberKycUseCase
    private lateinit var toggleMemberStatusUseCase: ToggleMemberStatusUseCase

    private val sampleMember = CircleMember(
        memberDocId = userId,
        memberCode = "FC-001",
        email = "alice@example.com",
        name = "Alice",
        phone = "01711111111",
        role = MemberRole.ADMIN,
        status = MemberStatus.ACTIVE,
        totalContributed = 200_000L,
        joinedAt = 1000L,
        lastActiveAt = 2000L
    )

    private val sampleKyc = MemberKyc(
        memberDocId = userId,
        nidNumber = "19882692015000123",
        maskedNid = "•••• •••• 0123",
        nomineeName = "Nasrin Akter",
        nomineePhone = "01812345678",
        nomineeRelation = "Spouse"
    )

    @Before
    fun setUp() {
        observeMemberUseCase = ObserveMemberUseCase(memberRepository)
        observeCircleMembersUseCase = ObserveCircleMembersUseCase(memberRepository)
        getMemberKycUseCase = GetMemberKycUseCase(memberRepository)
        toggleMemberStatusUseCase = ToggleMemberStatusUseCase(memberRepository, fundRepository)
    }

    @Test
    fun observeMemberUseCase_delegatesToRepository() = runTest {
        every { memberRepository.observeMember(fundId, userId) } returns flowOf(sampleMember)

        val result = observeMemberUseCase(fundId, userId).first()

        assertThat(result).isNotNull()
        assertThat(result?.memberDocId).isEqualTo(userId)
        assertThat(result?.name).isEqualTo("Alice")
    }

    @Test
    fun observeCircleMembersUseCase_delegatesToRepository() = runTest {
        every { memberRepository.observeMembers(fundId) } returns flowOf(listOf(sampleMember))

        val result = observeCircleMembersUseCase(fundId).first()

        assertThat(result).hasSize(1)
        assertThat(result[0].memberDocId).isEqualTo(userId)
    }

    @Test
    fun getMemberKycUseCase_delegatesToRepository() = runTest {
        coEvery { memberRepository.getMemberKyc(fundId, userId) } returns Result.success(sampleKyc)

        val result = getMemberKycUseCase(fundId, userId)

        assertThat(result.isSuccess).isTrue()
        assertThat(result.getOrThrow().maskedNid).isEqualTo("•••• •••• 0123")
    }

    private val email = "alice@example.com"

    private fun circleListing(vararg emails: String) {
        every { fundRepository.observeCircle(fundId) } returns flowOf(
            FundCircle(
                id = fundId, name = "Circle", description = null, currency = Currency.BDT, adminId = "admin",
                adminEmail = "admin@example.com", memberEmails = listOf("admin@example.com") + emails,
                memberCount = emails.size + 1, totalDeposits = 0L, totalExpenses = 0L, recordedBalance = 0L,
                isLocked = false, createdAt = 1L
            )
        )
    }

    @Test
    fun toggleMemberStatusUseCase_deactivating_takesOneOffTheMemberCount_andKeepsTheEmail() = runTest {
        circleListing(email)
        coEvery { memberRepository.toggleMemberStatus(any(), any(), any(), any(), any(), any()) } returns Result.success(Unit)

        val result = toggleMemberStatusUseCase(fundId, userId, email, from = MemberStatus.ACTIVE, to = MemberStatus.INACTIVE)

        assertThat(result.isSuccess).isTrue()
        coVerify(exactly = 1) { memberRepository.toggleMemberStatus(fundId, userId, email, MemberStatus.INACTIVE, -1, 0) }
    }

    @Test
    fun toggleMemberStatusUseCase_markingLeft_takesTheEmailOffTheCircle() = runTest {
        circleListing(email)

        toggleMemberStatusUseCase(fundId, userId, email, from = MemberStatus.ACTIVE, to = MemberStatus.LEFT)

        coVerify(exactly = 1) { memberRepository.toggleMemberStatus(fundId, userId, email, MemberStatus.LEFT, -1, -1) }
    }

    @Test
    fun toggleMemberStatusUseCase_markingADeactivatedMemberLeft_takesTheEmailOff_andLeavesTheCount() = runTest {
        circleListing(email)

        toggleMemberStatusUseCase(fundId, userId, email, from = MemberStatus.INACTIVE, to = MemberStatus.LEFT)

        coVerify(exactly = 1) { memberRepository.toggleMemberStatus(fundId, userId, email, MemberStatus.LEFT, 0, -1) }
    }

    @Test
    fun toggleMemberStatusUseCase_reactivatingSomeoneWhoLeft_putsTheEmailBack() = runTest {
        circleListing()
        coEvery { memberRepository.getCircleCount(email) } returns Result.success(4)

        toggleMemberStatusUseCase(fundId, userId, email, from = MemberStatus.LEFT, to = MemberStatus.ACTIVE)

        coVerify(exactly = 1) { memberRepository.toggleMemberStatus(fundId, userId, email, MemberStatus.ACTIVE, 1, 1) }
    }

    @Test
    fun toggleMemberStatusUseCase_reactivatingSomeoneWhoLeftAndIsInFiveCircles_refusesWithoutWriting() = runTest {
        circleListing()
        coEvery { memberRepository.getCircleCount(email) } returns Result.success(5)

        val result = toggleMemberStatusUseCase(fundId, userId, email, from = MemberStatus.LEFT, to = MemberStatus.ACTIVE)

        assertThat(result.exceptionOrNull()).isEqualTo(FundCircleError.Business.MemberCircleLimitReached)
        coVerify(exactly = 0) { memberRepository.toggleMemberStatus(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun toggleMemberStatusUseCase_reactivatingSomeoneMarkedLeftBeforeTheFix_leavesTheEmailAlone() = runTest {
        circleListing(email)

        toggleMemberStatusUseCase(fundId, userId, email, from = MemberStatus.LEFT, to = MemberStatus.ACTIVE)

        coVerify(exactly = 1) { memberRepository.toggleMemberStatus(fundId, userId, email, MemberStatus.ACTIVE, 1, 0) }
        coVerify(exactly = 0) { memberRepository.getCircleCount(any()) }
    }

    @Test
    fun toggleMemberStatusUseCase_invitedToActive_leavesTheCountAlone() = runTest {
        circleListing(email)

        toggleMemberStatusUseCase(fundId, userId, email, from = MemberStatus.PENDING, to = MemberStatus.ACTIVE)

        coVerify(exactly = 1) { memberRepository.toggleMemberStatus(fundId, userId, email, MemberStatus.ACTIVE, 0, 0) }
    }

    @Test
    fun toggleMemberStatusUseCase_whenTheCircleCannotBeRead_failsWithoutWriting() = runTest {
        every { fundRepository.observeCircle(fundId) } returns flow { throw IllegalStateException("offline") }

        val result = toggleMemberStatusUseCase(fundId, userId, email, from = MemberStatus.ACTIVE, to = MemberStatus.LEFT)

        assertThat(result.isFailure).isTrue()
        coVerify(exactly = 0) { memberRepository.toggleMemberStatus(any(), any(), any(), any(), any(), any()) }
    }
}
