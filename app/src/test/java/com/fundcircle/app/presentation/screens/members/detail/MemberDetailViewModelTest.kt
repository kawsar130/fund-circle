package com.fundcircle.app.presentation.screens.members.detail

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.MemberKyc
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.model.UserSession
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.usecase.GetMemberDepositsUseCase
import com.fundcircle.app.domain.usecase.GetMemberKycUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleUseCase
import com.fundcircle.app.domain.usecase.ObserveMemberUseCase
import com.fundcircle.app.domain.usecase.ToggleMemberStatusUseCase
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MemberDetailViewModelTest {

    private val observeMemberUseCase: ObserveMemberUseCase = mockk(relaxed = true)
    private val observeCircleUseCase: ObserveCircleUseCase = mockk(relaxed = true)
    private val getMemberDepositsUseCase: GetMemberDepositsUseCase = mockk(relaxed = true)
    private val getMemberKycUseCase: GetMemberKycUseCase = mockk(relaxed = true)
    private val toggleMemberStatusUseCase: ToggleMemberStatusUseCase = mockk(relaxed = true)
    private val authRepository: AuthRepository = mockk(relaxed = true)
    private val networkMonitor: NetworkMonitor = mockk(relaxed = true)

    private val testDispatcher = StandardTestDispatcher()
    private val fundId = "fund-test-101"
    private val targetUserId = "usr-2"

    private val isOnlineFlow = MutableStateFlow(true)
    private val userSessionFlow = MutableStateFlow<UserSession?>(null)

    private val sampleAdmin = UserSession(
        uid = "usr-admin",
        email = "admin@example.com",
        displayName = "Admin",
        photoUrl = null,
        idToken = "token",
        activeCircleId = fundId
    )

    private val sampleCircle = FundCircle(
        id = fundId,
        name = "Apex Syndicate",
        description = null,
        currency = Currency.BDT,
        adminId = "usr-admin",
        adminEmail = "admin@example.com",
        memberEmails = listOf("admin@example.com", "rahim@example.com"),
        memberCount = 2,
        totalDeposits = 250_000L,
        totalExpenses = 0L,
        recordedBalance = 250_000L,
        isLocked = false,
        createdAt = 1000L
    )

    private val sampleKyc = com.fundcircle.app.domain.model.MemberKyc(
        userId = targetUserId, nidNumber = "1234567890", maskedNid = "******7890", nomineeName = "Nasrin Akter",
        nomineePhone = "01812345678", nomineeRelation = "Spouse"
    )

    private val sampleMember = CircleMember(
        userId = targetUserId,
        memberId = "FC-002",
        email = "rahim@example.com",
        name = "Rahim Uddin",
        phone = "01722222222",
        role = MemberRole.MEMBER,
        status = MemberStatus.ACTIVE,
        totalContributed = 250_000L,
        joinedAt = 1000L,
        lastActiveAt = 2000L
    )

    private val sampleDeposits = listOf(
        Deposit(
            id = "dep-1",
            fundId = fundId,
            memberId = targetUserId,
            memberEmail = "rahim@example.com",
            memberName = "Rahim Uddin",
            amount = 150_000L,
            depositDate = 2000L,
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            note = "Seed capital",
            isVoid = false,
            voidMetadata = null
        ),
        Deposit(
            id = "dep-2",
            fundId = fundId,
            memberId = targetUserId,
            memberEmail = "rahim@example.com",
            memberName = "Rahim Uddin",
            amount = 100_000L,
            depositDate = 3000L,
            paymentMethod = PaymentMethod.BANK_TRANSFER,
            note = "Tranche 2",
            isVoid = false,
            voidMetadata = null
        )
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { networkMonitor.isOnline } returns isOnlineFlow
        every { authRepository.userSession } returns userSessionFlow
        every { observeCircleUseCase(fundId) } returns flowOf(sampleCircle)
        every { observeMemberUseCase(any(), any()) } returns flowOf(sampleMember)
        every { getMemberDepositsUseCase(any(), any(), any()) } returns flowOf(sampleDeposits)
        every { getMemberDepositsUseCase(any(), any()) } returns flowOf(sampleDeposits)
        coEvery { getMemberKycUseCase(any(), any()) } returns Result.failure(FundCircleError.NotFound.ResourceNotFound)
        userSessionFlow.value = sampleAdmin
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): MemberDetailViewModel {
        val savedStateHandle = SavedStateHandle(mapOf("fundId" to fundId, "userId" to targetUserId))
        return MemberDetailViewModel(
            observeMemberUseCase = observeMemberUseCase,
            observeCircleUseCase = observeCircleUseCase,
            getMemberDepositsUseCase = getMemberDepositsUseCase,
            getMemberKycUseCase = getMemberKycUseCase,
            toggleMemberStatusUseCase = toggleMemberStatusUseCase,
            authRepository = authRepository,
            networkMonitor = networkMonitor,
            clock = { 5_000L },
            savedStateHandle = savedStateHandle
        )
    }

    @Test
    fun init_loadsMemberAndDeposits_setsAdminAndSelfFlags() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.member?.name).isEqualTo("Rahim Uddin")
        assertThat(state.member?.totalContributed).isEqualTo(250_000L)
        assertThat(state.deposits).hasSize(2)
        assertThat(state.isAdmin).isTrue()
        assertThat(state.isSelf).isFalse()
        assertThat(state.page?.name).isEqualTo("Rahim Uddin")
        assertThat(state.page?.deposits).hasSize(2)
        assertThat(state.page?.actions).containsExactly(MemberAction.DEACTIVATE, MemberAction.MARK_LEFT).inOrder()
    }

    @Test
    fun loadDeposits_keepsTheStoredMemberTotal_insteadOfSummingTheLedger() = runTest {
        val depositsWithVoid = listOf(
            sampleDeposits[0], // 150_000 active
            sampleDeposits[1].copy(isVoid = true) // 100_000 voided
        )
        every { getMemberDepositsUseCase(any(), any(), any()) } returns flowOf(depositsWithVoid)

        val viewModel = createViewModel()
        advanceUntilIdle()

        // Invariant 2: the total comes from the member document, never from the deposit list
        val state = viewModel.uiState.value
        assertThat(state.deposits).hasSize(2)
        assertThat(state.member?.totalContributed).isEqualTo(250_000L)
    }

    @Test
    fun clickDeposit_emitsNavigateToTransactionDetailEffect() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.uiEffect.test {
            viewModel.onAction(MemberDetailUiAction.ClickDeposit("dep-1"))
            val effect = awaitItem()
            assertThat(effect).isEqualTo(
                MemberDetailUiEffect.NavigateToTransactionDetail(fundId, "dep-1", isExpense = false)
            )
        }
    }

    @Test
    fun statusChange_success_saysWhatHappened() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()
        coEvery { toggleMemberStatusUseCase(fundId, targetUserId, "rahim@example.com", MemberStatus.ACTIVE, MemberStatus.INACTIVE) } returns Result.success(Unit)

        viewModel.onAction(MemberDetailUiAction.RequestStatusChange(MemberAction.DEACTIVATE))
        assertThat(viewModel.uiState.value.pendingAction).isEqualTo(MemberAction.DEACTIVATE)

        viewModel.uiEffect.test {
            viewModel.onAction(MemberDetailUiAction.ConfirmStatusChange)
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(
                MemberDetailUiEffect.ShowSnackbar(UiText.StringResource(R.string.member_done_deactivated))
            )
        }
        coVerify(exactly = 1) { toggleMemberStatusUseCase(fundId, targetUserId, "rahim@example.com", MemberStatus.ACTIVE, MemberStatus.INACTIVE) }
        assertThat(viewModel.uiState.value.pendingAction).isNull()
        assertThat(viewModel.uiState.value.isUpdatingStatus).isFalse()
    }

    @Test
    fun statusChange_markLeftAndReactivate_sayWhatHappened() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()
        coEvery { toggleMemberStatusUseCase(any(), any(), any(), any(), any()) } returns Result.success(Unit)

        viewModel.uiEffect.test {
            viewModel.onAction(MemberDetailUiAction.RequestStatusChange(MemberAction.MARK_LEFT))
            viewModel.onAction(MemberDetailUiAction.ConfirmStatusChange)
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(MemberDetailUiEffect.ShowSnackbar(UiText.StringResource(R.string.member_done_left)))

            viewModel.onAction(MemberDetailUiAction.RequestStatusChange(MemberAction.REACTIVATE))
            viewModel.onAction(MemberDetailUiAction.ConfirmStatusChange)
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(MemberDetailUiEffect.ShowSnackbar(UiText.StringResource(R.string.member_done_reactivated)))
        }
        coVerify { toggleMemberStatusUseCase(fundId, targetUserId, "rahim@example.com", MemberStatus.ACTIVE, MemberStatus.LEFT) }
        coVerify { toggleMemberStatusUseCase(fundId, targetUserId, "rahim@example.com", any(), MemberStatus.ACTIVE) }
    }

    @Test
    fun statusChange_whenThePersonIsInFiveCircles_saysSo() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()
        coEvery { toggleMemberStatusUseCase(any(), any(), any(), any(), any()) } returns
            Result.failure(FundCircleError.Business.MemberCircleLimitReached)

        viewModel.onAction(MemberDetailUiAction.RequestStatusChange(MemberAction.REACTIVATE))
        viewModel.uiEffect.test {
            viewModel.onAction(MemberDetailUiAction.ConfirmStatusChange)
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(
                MemberDetailUiEffect.ShowSnackbar(UiText.StringResource(R.string.add_member_error_circle_limit))
            )
        }
    }

    @Test
    fun statusChange_failure_neverShowsRawMessage() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()
        coEvery { toggleMemberStatusUseCase(any(), any(), any(), any(), any()) } returns Result.failure(RuntimeException("PERMISSION_DENIED"))

        viewModel.onAction(MemberDetailUiAction.RequestStatusChange(MemberAction.DEACTIVATE))
        viewModel.uiEffect.test {
            viewModel.onAction(MemberDetailUiAction.ConfirmStatusChange)
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(MemberDetailUiEffect.ShowSnackbar(UiText.StringResource(R.string.member_error_update)))
        }
        assertThat(viewModel.uiState.value.pendingAction).isNull()
    }

    @Test
    fun kyc_notLoadedForMembers() = runTest {
        // The signed-in member looks at their own page: no Details panel, so no National ID is read.
        userSessionFlow.value = sampleAdmin.copy(uid = targetUserId, email = "rahim@example.com")
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.isSelf).isTrue()
        assertThat(viewModel.uiState.value.page?.details).isNull()
        coVerify(exactly = 0) { getMemberKycUseCase(any(), any()) }
    }

    @Test
    fun kyc_loadedForAdmin() = runTest {
        createViewModel()
        advanceUntilIdle()
        coVerify(exactly = 1) { getMemberKycUseCase(fundId, targetUserId) }
    }

    @Test
    fun memberNotFound_setsLoadError() = runTest {
        every { observeMemberUseCase(any(), any()) } returns flowOf(null)
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.loadError).isEqualTo(UiText.StringResource(R.string.member_error_not_found))
    }

    @Test
    fun toggleRevealNid_flipsRevealedState() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.isNidRevealed).isFalse()
        viewModel.onAction(MemberDetailUiAction.ToggleRevealNid)
        assertThat(viewModel.uiState.value.isNidRevealed).isTrue()
        viewModel.onAction(MemberDetailUiAction.ToggleRevealNid)
        assertThat(viewModel.uiState.value.isNidRevealed).isFalse()
    }

    @Test
    fun navigateToProfileEdit_emitsEffect() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.uiEffect.test {
            viewModel.onAction(MemberDetailUiAction.NavigateToProfileEdit)
            val effect = awaitItem()
            assertThat(effect).isEqualTo(MemberDetailUiEffect.NavigateToProfileEdit(fundId))
        }
    }

    @Test
    fun confirmStatusChange_circleAdminIsNeverChanged() = runTest {
        val savedStateHandle = SavedStateHandle(mapOf("fundId" to fundId, "userId" to "usr-admin"))
        val viewModel = MemberDetailViewModel(
            observeMemberUseCase = observeMemberUseCase,
            observeCircleUseCase = observeCircleUseCase,
            getMemberDepositsUseCase = getMemberDepositsUseCase,
            getMemberKycUseCase = getMemberKycUseCase,
            toggleMemberStatusUseCase = toggleMemberStatusUseCase,
            authRepository = authRepository,
            networkMonitor = networkMonitor,
            clock = { 5_000L },
            savedStateHandle = savedStateHandle
        )
        advanceUntilIdle()

        viewModel.onAction(MemberDetailUiAction.RequestStatusChange(MemberAction.DEACTIVATE))
        viewModel.onAction(MemberDetailUiAction.ConfirmStatusChange)
        advanceUntilIdle()

        coVerify(exactly = 0) { toggleMemberStatusUseCase(any(), any(), any(), any(), any()) }
        assertThat(viewModel.uiState.value.pendingAction).isNull()
    }

    @Test
    fun details_loadOnce_forTheSameMember() = runTest {
        // A member document update (say lastActiveAt) re-emits the same member; details don't reload.
        every { observeMemberUseCase(any(), any()) } returns flowOf(sampleMember, sampleMember.copy(lastActiveAt = 9_000L))
        coEvery { getMemberKycUseCase(any(), any()) } returns Result.success(sampleKyc)
        createViewModel()
        advanceUntilIdle()

        coVerify(exactly = 1) { getMemberKycUseCase(fundId, targetUserId) }
    }

    @Test
    fun details_thatFailToLoad_sayTheyFailed_andRetryLoadsAgain() = runTest {
        coEvery { getMemberKycUseCase(any(), any()) } returns Result.failure(IllegalStateException("offline"))
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.kycFailed).isTrue()
        assertThat(viewModel.uiState.value.page?.detailsFailed).isTrue()

        coEvery { getMemberKycUseCase(any(), any()) } returns Result.success(sampleKyc)
        viewModel.onAction(MemberDetailUiAction.RetryDetails)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.kycFailed).isFalse()
        assertThat(viewModel.uiState.value.kyc).isEqualTo(sampleKyc)
        coVerify(exactly = 2) { getMemberKycUseCase(fundId, targetUserId) }
    }

    @Test
    fun theAdminOnTheirOwnPage_doesNotReadTheirNationalId() = runTest {
        // The admin is Rahim here: their own page links to My details and has no Details panel.
        every { observeCircleUseCase(fundId) } returns flowOf(sampleCircle.copy(adminId = targetUserId, adminEmail = "rahim@example.com"))
        userSessionFlow.value = sampleAdmin.copy(uid = targetUserId, email = "rahim@example.com")
        createViewModel()
        advanceUntilIdle()

        coVerify(exactly = 0) { getMemberKycUseCase(any(), any()) }
    }

    @Test
    fun retryDetails_showsLoadingUntilItEnds() = runTest {
        coEvery { getMemberKycUseCase(any(), any()) } returns Result.failure(IllegalStateException("offline"))
        val viewModel = createViewModel()
        advanceUntilIdle()
        val answer = CompletableDeferred<Result<MemberKyc>>()
        coEvery { getMemberKycUseCase(any(), any()) } coAnswers { answer.await() }

        viewModel.onAction(MemberDetailUiAction.RetryDetails)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.kycLoading).isTrue()

        answer.complete(Result.success(sampleKyc))
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.kycLoading).isFalse()
        assertThat(viewModel.uiState.value.kyc).isEqualTo(sampleKyc)
    }

    @Test
    fun switchingMember_clearsTheOldDetails() = runTest {
        coEvery { getMemberKycUseCase(any(), any()) } returns Result.success(sampleKyc)
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.kyc).isEqualTo(sampleKyc)
        val other = sampleMember.copy(userId = "user-other", email = "other@example.com", name = "Other Person")
        every { observeMemberUseCase(fundId, "user-other") } returns flowOf(other)
        coEvery { getMemberKycUseCase(fundId, "user-other") } coAnswers { CompletableDeferred<Result<MemberKyc>>().await() }

        viewModel.onAction(MemberDetailUiAction.Init(fundId, "user-other"))
        advanceUntilIdle()

        // Rahim's National ID must never show on someone else's page while theirs loads.
        assertThat(viewModel.uiState.value.kyc).isNull()
        assertThat(viewModel.uiState.value.kycFailed).isFalse()
    }

    @Test
    fun aNullMember_setsMemberMissing() = runTest {
        every { observeMemberUseCase(any(), any()) } returns flowOf(null)
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.memberMissing).isTrue()
    }

    @Test
    fun noDetailsGiven_isNotAFailure() = runTest {
        // setUp answers NotFound: nothing given yet, which reads "Not provided yet", not "Could not load".
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.kycFailed).isFalse()
    }

    @Test
    fun aLoadErrorAfterTheMemberWentMissing_offersTryAgain_notNotInTheCircle() = runTest {
        every { observeMemberUseCase(any(), any()) } returns kotlinx.coroutines.flow.flow {
            emit(null)
            throw java.io.IOException("offline")
        }
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.memberMissing).isFalse()
        assertThat(viewModel.uiState.value.loadError).isEqualTo(UiText.StringResource(R.string.member_error_loading))
    }

    @Test
    fun anAutomaticReload_afterAFailure_showsLoading() = runTest {
        val memberFlow = MutableStateFlow<CircleMember?>(sampleMember)
        every { observeMemberUseCase(any(), any()) } returns memberFlow
        coEvery { getMemberKycUseCase(any(), any()) } returns Result.failure(IllegalStateException("offline"))
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.kycFailed).isTrue()
        val answer = CompletableDeferred<Result<MemberKyc>>()
        coEvery { getMemberKycUseCase(any(), any()) } coAnswers { answer.await() }

        // Any update to the member loads the failed details again, without a tap.
        memberFlow.value = sampleMember.copy(lastActiveAt = 9_000L)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.kycLoading).isTrue()

        answer.complete(Result.success(sampleKyc))
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.kycLoading).isFalse()
    }
}

