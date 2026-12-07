package com.fundcircle.app.presentation.screens.detail

import org.robolectric.RobolectricTestRunner
import org.junit.runner.RunWith
import com.fundcircle.app.presentation.navigation.ScreenRoute
import androidx.navigation.testing.invoke
import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.fundcircle.app.R
import com.fundcircle.app.core.common.Clock
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.Expense
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.model.UserSession
import com.fundcircle.app.domain.model.VoidMetadata
import com.fundcircle.app.domain.model.WriteStatus
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.usecase.ObserveCircleMembersUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleUseCase
import com.fundcircle.app.domain.usecase.ObserveDepositUseCase
import com.fundcircle.app.domain.usecase.ObserveExpenseUseCase
import com.fundcircle.app.domain.usecase.VoidTransactionUseCase
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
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
/** Robolectric: the ViewModel reads its route with toRoute, which needs a real Bundle. */
@RunWith(RobolectricTestRunner::class)
class TransactionDetailViewModelTest {

    private val observeDepositUseCase: ObserveDepositUseCase = mockk(relaxed = true)
    private val observeExpenseUseCase: ObserveExpenseUseCase = mockk(relaxed = true)
    private val observeCircleUseCase: ObserveCircleUseCase = mockk(relaxed = true)
    private val voidTransactionUseCase: VoidTransactionUseCase = mockk(relaxed = true)
    private val observeCircleMembersUseCase: ObserveCircleMembersUseCase = mockk()
    private val clock = Clock { 3_000L }
    private val networkMonitor: NetworkMonitor = mockk(relaxed = true)
    private val authRepository: AuthRepository = mockk(relaxed = true)

    private val testDispatcher = StandardTestDispatcher()

    private val fundId = "fund-circle-1"
    private val depositId = "dep-101"
    private val expenseId = "exp-202"

    private val isOnlineFlow = MutableStateFlow(true)
    private val userSessionFlow = MutableStateFlow<UserSession?>(null)

    private val sampleAdminUser = UserSession(
        uid = "admin-uid-1",
        email = "admin@fundcircle.app",
        displayName = "Circle Admin",
        photoUrl = null,
        idToken = "token-1",
        activeCircleId = fundId
    )

    private val sampleMemberUser = UserSession(
        uid = "member-uid-2",
        email = "member@fundcircle.app",
        displayName = "Regular Member",
        photoUrl = null,
        idToken = "token-2",
        activeCircleId = fundId
    )

    private val sampleCircle = FundCircle(
        id = fundId,
        name = "Capital Alpha",
        description = "Investment Pool",
        currency = Currency.BDT,
        adminId = "admin-uid-1",
        adminEmail = "admin@fundcircle.app",
        memberEmails = listOf("admin@fundcircle.app", "member@fundcircle.app"),
        memberCount = 2,
        totalDeposits = 100_000L,
        totalExpenses = 25_000L,
        recordedBalance = 75_000L,
        isLocked = false,
        createdAt = 1_000L
    )

    private val sampleDeposit = Deposit(
        id = depositId,
        fundId = fundId,
        memberId = "mem-1",
        memberEmail = "member@fundcircle.app",
        memberName = "Tareq Hasan",
        amount = 100_000L,
        depositDate = 2_000L,
        paymentMethod = PaymentMethod.BANK_TRANSFER,
        note = "Tranche 1",
        isVoid = false
    )

    private val sampleExpense = Expense(
        id = expenseId,
        fundId = fundId,
        amount = 25_000L,
        expenseDate = 2_500L,
        category = ExpenseCategory.OFFICE_AND_ADMINISTRATION,
        description = "Office chairs",
        paymentMethod = PaymentMethod.MOBILE_BANKING,
        paidBy = "Apex Stationery",
        createdBy = "admin-uid-1",
        creatorEmail = "admin@fundcircle.app",
        isVoid = false
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { networkMonitor.isOnline } returns isOnlineFlow
        every { authRepository.userSession } returns userSessionFlow
        every { observeCircleUseCase(fundId) } returns flowOf(sampleCircle)
        every { observeCircleMembersUseCase(fundId) } returns flowOf(emptyList())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(
        isExpense: Boolean = false,
        txId: String = if (isExpense) expenseId else depositId
    ): TransactionDetailViewModel {
        val savedStateHandle = SavedStateHandle(route = ScreenRoute.TransactionDetail(fundId = fundId, txId = txId, isExpense = isExpense))
        return TransactionDetailViewModel(
            savedStateHandle = savedStateHandle,
            observeDepositUseCase = observeDepositUseCase,
            observeExpenseUseCase = observeExpenseUseCase,
            observeCircleUseCase = observeCircleUseCase,
            voidTransactionUseCase = voidTransactionUseCase,
            observeCircleMembersUseCase = observeCircleMembersUseCase,
            networkMonitor = networkMonitor,
            authRepository = authRepository,
            clock = clock
        )
    }

    @Test
    fun init_loadsDepositDetails_andResolvesAdminState() = runTest {
        userSessionFlow.value = sampleAdminUser
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(sampleDeposit)

        val viewModel = createViewModel(isExpense = false, txId = depositId)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.deposit).isEqualTo(sampleDeposit)
        assertThat(state.isAdmin).isTrue()
        assertThat(state.adminEmail).isEqualTo("admin@fundcircle.app")
        assertThat(state.currency).isEqualTo(Currency.BDT)
        assertThat(state.isVoid).isFalse()
        assertThat(state.originalAmount).isEqualTo(100_000L)
    }

    @Test
    fun init_loadsExpenseDetails_successfully() = runTest {
        userSessionFlow.value = sampleMemberUser
        every { observeExpenseUseCase(fundId, expenseId) } returns flowOf(sampleExpense)

        val viewModel = createViewModel(isExpense = true, txId = expenseId)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.expense).isEqualTo(sampleExpense)
        assertThat(state.isAdmin).isFalse()
        assertThat(state.isExpense).isTrue()
        assertThat(state.originalAmount).isEqualTo(25_000L)
    }

    @Test
    fun init_whenReversed_setsVoidAndExposesAuditMetadata() = runTest {
        val voidedDeposit = sampleDeposit.copy(
            isVoid = true,
            voidMetadata = VoidMetadata(
                reason = "Duplicate voucher entered",
                voidedAt = 5_000L,
                voidedBy = "admin@fundcircle.app"
            )
        )
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(voidedDeposit)

        val viewModel = createViewModel(isExpense = false, txId = depositId)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isVoid).isTrue()
        assertThat(state.deposit?.voidMetadata?.reason).isEqualTo("Duplicate voucher entered")
    }

    @Test
    fun aFailedLoad_offersRetry_andRetryLoadsAgain() = runTest {
        every { observeDepositUseCase(fundId, depositId) } returns kotlinx.coroutines.flow.flow { throw java.io.IOException("offline") }
        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.loadProblem).isEqualTo(EntryLoadProblem.FAILED)

        every { observeDepositUseCase(fundId, depositId) } returns flowOf(sampleDeposit)
        viewModel.onAction(TransactionDetailUiAction.Retry)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.loadProblem).isNull()
        assertThat(viewModel.uiState.value.deposit).isEqualTo(sampleDeposit)
    }

    @Test
    fun aFailureAfterTheEntryShows_keepsIt_andOffersTryAgainInASnackbar() = runTest {
        every { observeDepositUseCase(fundId, depositId) } returns kotlinx.coroutines.flow.flow {
            emit(sampleDeposit)
            throw java.io.IOException("offline")
        }
        val viewModel = createViewModel(isExpense = false)

        viewModel.uiEffect.test {
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(
                TransactionDetailUiEffect.ShowSnackbar(UiText.StringResource(R.string.entry_error_loading), retry = true)
            )
        }
        assertThat(viewModel.uiState.value.facts).isNotNull()
    }

    @Test
    fun anEntryThatDisappearsAfterBeingShown_isNotAvailable_andCannotBeReversed() = runTest {
        // An offline save the server later refused: Firestore drops it, so the listener sends null.
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(sampleDeposit, null)
        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.facts).isNull()
        assertThat(state.loadProblem).isEqualTo(EntryLoadProblem.NOT_FOUND)
        assertThat(state.canReverse).isFalse()
    }

    @Test
    fun aMissingEntry_isNotFound() = runTest {
        every { observeDepositUseCase(fundId, "dep-missing") } returns flowOf(null)

        val viewModel = createViewModel(isExpense = false, txId = "dep-missing")
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.loadProblem).isEqualTo(EntryLoadProblem.NOT_FOUND)
    }

    @Test
    fun init_whenTransactionNotFound_emitsError() = runTest {
        every { observeDepositUseCase(fundId, "dep-missing") } returns flowOf(null)

        val viewModel = createViewModel(isExpense = false, txId = "dep-missing")
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.deposit).isNull()
        assertThat(state.errorMessage).isNotNull()
    }

    @Test
    fun networkState_whenOffline_updatesIsOfflineState() = runTest {
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(sampleDeposit)
        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.isOffline).isFalse()

        isOnlineFlow.value = false
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.isOffline).isTrue()
    }

    @Test
    fun clickBack_emitsNavigateBackEffect() = runTest {
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(sampleDeposit)
        val viewModel = createViewModel()

        viewModel.uiEffect.test {
            viewModel.onAction(TransactionDetailUiAction.ClickBack)
            val effect = awaitItem()
            assertThat(effect).isEqualTo(TransactionDetailUiEffect.NavigateBack)
        }
    }

    @Test
    fun openReverseDialog_whenAdminAndNotVoidAndNotLocked_showsDialog() = runTest {
        userSessionFlow.value = sampleAdminUser
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(sampleDeposit)

        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.showReverseSheet).isFalse()

        viewModel.onAction(TransactionDetailUiAction.OpenReverseSheet)
        assertThat(viewModel.uiState.value.showReverseSheet).isTrue()

        viewModel.onAction(TransactionDetailUiAction.DismissReverseSheet)
        assertThat(viewModel.uiState.value.showReverseSheet).isFalse()
    }

    @Test
    fun openReverseDialog_whenNotAdmin_doesNotShowDialog() = runTest {
        userSessionFlow.value = sampleMemberUser
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(sampleDeposit)

        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()

        viewModel.onAction(TransactionDetailUiAction.OpenReverseSheet)
        assertThat(viewModel.uiState.value.showReverseSheet).isFalse()
    }

    @Test
    fun openReverseDialog_whenCircleLocked_doesNotShowDialog() = runTest {
        userSessionFlow.value = sampleAdminUser
        val lockedCircle = sampleCircle.copy(isLocked = true)
        every { observeCircleUseCase(fundId) } returns flowOf(lockedCircle)
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(sampleDeposit)

        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()

        viewModel.onAction(TransactionDetailUiAction.OpenReverseSheet)
        assertThat(viewModel.uiState.value.showReverseSheet).isFalse()
    }

    @Test
    fun openReverseDialog_whenAlreadyVoid_doesNotShowDialog() = runTest {
        userSessionFlow.value = sampleAdminUser
        val voidedDeposit = sampleDeposit.copy(isVoid = true)
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(voidedDeposit)

        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()

        viewModel.onAction(TransactionDetailUiAction.OpenReverseSheet)
        assertThat(viewModel.uiState.value.showReverseSheet).isFalse()
    }

    @Test
    fun confirmReversal_whenSuccessful_updatesStateAndEmitsSnackbar() = runTest {
        userSessionFlow.value = sampleAdminUser
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(sampleDeposit)
        coEvery {
            voidTransactionUseCase(
                fundId = fundId,
                isExpense = false,
                transactionId = depositId,
                originalAmount = 100_000L,
                voidReason = "Wrong entry recorded",
                adminEmail = "admin@fundcircle.app"
            )
        } returns Result.success(WriteStatus.SYNCED)

        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()

        viewModel.onAction(TransactionDetailUiAction.OpenReverseSheet)
        assertThat(viewModel.uiState.value.showReverseSheet).isTrue()

        viewModel.uiEffect.test {
            viewModel.onAction(TransactionDetailUiAction.ConfirmReversal("Wrong entry recorded"))
            advanceUntilIdle()

            val effect = awaitItem()
            assertThat(effect).isInstanceOf(TransactionDetailUiEffect.ShowSnackbar::class.java)
        }

        assertThat(viewModel.uiState.value.showReverseSheet).isFalse()
        assertThat(viewModel.uiState.value.isReversing).isFalse()
    }

    private fun stubReversal(reason: String, result: Result<WriteStatus>) {
        coEvery {
            voidTransactionUseCase(
                fundId = fundId, isExpense = false, transactionId = depositId, originalAmount = 100_000L,
                voidReason = reason, adminEmail = "admin@fundcircle.app"
            )
        } returns result
    }

    @Test
    fun alreadyReversed_keepsSheet_andShowsMessageInIt() = runTest {
        userSessionFlow.value = sampleAdminUser
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(sampleDeposit)
        stubReversal("Wrong entry", Result.failure(FundCircleError.Conflict.TransactionAlreadyVoided(depositId)))
        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()

        viewModel.onAction(TransactionDetailUiAction.OpenReverseSheet)
        viewModel.onAction(TransactionDetailUiAction.ConfirmReversal("Wrong entry"))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isReversing).isFalse()
        assertThat(state.showReverseSheet).isTrue()
        assertThat(state.reverseError).isEqualTo(UiText.StringResource(R.string.reverse_error_already_reversed))
        assertThat(state.errorMessage).isNull()
    }

    @Test
    fun reasonTooShort_setsReverseError_andKeepsSheet() = runTest {
        userSessionFlow.value = sampleAdminUser
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(sampleDeposit)
        stubReversal("abcd", Result.failure(FundCircleError.Validation.VoidReasonRequired(4)))
        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()

        viewModel.onAction(TransactionDetailUiAction.OpenReverseSheet)
        viewModel.onAction(TransactionDetailUiAction.ConfirmReversal("abcd"))
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.showReverseSheet).isTrue()
        assertThat(viewModel.uiState.value.reverseError).isEqualTo(UiText.StringResource(R.string.reverse_reason_error))

        viewModel.onAction(TransactionDetailUiAction.DismissReverseSheet)
        viewModel.onAction(TransactionDetailUiAction.OpenReverseSheet)
        assertThat(viewModel.uiState.value.reverseError).isNull()
    }

    @Test
    fun success_closesSheet_andConfirms() = runTest {
        userSessionFlow.value = sampleAdminUser
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(sampleDeposit)
        stubReversal("Entered twice", Result.success(WriteStatus.PENDING_SYNC))
        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()

        viewModel.onAction(TransactionDetailUiAction.OpenReverseSheet)
        viewModel.uiEffect.test {
            viewModel.onAction(TransactionDetailUiAction.ConfirmReversal("Entered twice"))
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(TransactionDetailUiEffect.ShowSnackbar(UiText.StringResource(R.string.reverse_done_pending)))
        }
        assertThat(viewModel.uiState.value.showReverseSheet).isFalse()
    }

    @Test
    fun facts_buildFromEntryMembersAndCircle() = runTest {
        userSessionFlow.value = sampleMemberUser
        val tareq = mockk<CircleMember>(relaxed = true) {
            every { name } returns "Tareq Hasan"
            every { email } returns "member@fundcircle.app"
        }
        every { observeCircleMembersUseCase(fundId) } returns flowOf(listOf(tareq))
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(
            sampleDeposit.copy(isVoid = true, voidMetadata = VoidMetadata("Duplicate", 2_900L, "member@fundcircle.app"))
        )
        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()

        val facts = checkNotNull(viewModel.uiState.value.facts)
        assertThat(facts.amount).isEqualTo("+৳100,000")
        assertThat(facts.summary).isEqualTo(UiText.StringResource(R.string.entry_summary_deposit, "Tareq Hasan"))
        assertThat(facts.reversal.single { it.label == R.string.entry_fact_reversed_by }.value).isEqualTo(UiText.DynamicString("Tareq Hasan"))
        assertThat(viewModel.uiState.value.now).isEqualTo(3_000L)
    }

    @Test
    fun canReverse_onlyForAdmin_notReversed_notLocked() = runTest {
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(sampleDeposit)
        userSessionFlow.value = sampleAdminUser
        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.canReverse).isTrue()

        userSessionFlow.value = sampleMemberUser
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.canReverse).isFalse()
    }

    @Test
    fun copiedEntryId_confirms() = runTest {
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(sampleDeposit)
        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()
        viewModel.uiEffect.test {
            viewModel.onAction(TransactionDetailUiAction.CopiedEntryId)
            assertThat(awaitItem()).isEqualTo(TransactionDetailUiEffect.ShowSnackbar(UiText.StringResource(R.string.entry_id_copied)))
        }
    }

    @Test
    fun lockedCircleFailure_readsInTheNewWording() = runTest {
        userSessionFlow.value = sampleAdminUser
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(sampleDeposit)
        stubReversal("Entered twice", Result.failure(FundCircleError.Business.CircleLocked))
        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()
        viewModel.onAction(TransactionDetailUiAction.OpenReverseSheet)
        viewModel.onAction(TransactionDetailUiAction.ConfirmReversal("Entered twice"))
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.reverseError).isEqualTo(UiText.StringResource(R.string.reverse_error_locked))
    }

    @Test
    fun failureWithoutAMessage_fallsBackToSomethingWentWrong() = runTest {
        userSessionFlow.value = sampleAdminUser
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(sampleDeposit)
        stubReversal("Entered twice", Result.failure(IllegalStateException()))
        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()
        viewModel.onAction(TransactionDetailUiAction.OpenReverseSheet)
        viewModel.onAction(TransactionDetailUiAction.ConfirmReversal("Entered twice"))
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.reverseError).isEqualTo(UiText.StringResource(R.string.error_unexpected))
    }

    @Test
    fun missingEntry_readsInTheNewWording() = runTest {
        every { observeDepositUseCase(fundId, depositId) } returns flowOf(null)
        val viewModel = createViewModel(isExpense = false)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.errorMessage).isEqualTo(UiText.StringResource(R.string.entry_error_not_found))
    }
}
