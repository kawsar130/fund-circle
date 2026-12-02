package com.fundcircle.app.presentation.screens.transaction

import com.fundcircle.app.domain.model.WriteStatus
import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.model.UserSession
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.usecase.ObserveCircleMembersUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleUseCase
import com.fundcircle.app.domain.usecase.RecordDepositUseCase
import com.fundcircle.app.domain.usecase.RecordExpenseUseCase
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RecordTransactionViewModelTest {

    private val observeCircleUseCase: ObserveCircleUseCase = mockk(relaxed = true)
    private val observeCircleMembersUseCase: ObserveCircleMembersUseCase = mockk(relaxed = true)
    private val recordDepositUseCase: RecordDepositUseCase = mockk(relaxed = true)
    private val recordExpenseUseCase: RecordExpenseUseCase = mockk(relaxed = true)
    private val authRepository: AuthRepository = mockk(relaxed = true)

    private val testDispatcher = StandardTestDispatcher()
    private val testFundId = "fund-202"

    private val sampleMember = CircleMember(
        userId = "user-1",
        memberId = "FC-001",
        email = "member@fundcircle.app",
        name = "Rahim Uddin",
        role = MemberRole.MEMBER,
        status = MemberStatus.ACTIVE,
        totalContributed = 100_000L,
        joinedAt = 1_000L,
        lastActiveAt = 2_000L
    )

    private val sampleCircle = FundCircle(
        id = testFundId,
        name = "Test Syndicate",
        description = null,
        currency = Currency.BDT,
        adminId = "admin-1",
        adminEmail = "admin@fundcircle.app",
        memberEmails = listOf("admin@fundcircle.app"),
        memberCount = 1,
        totalDeposits = 100_000L,
        totalExpenses = 20_000L,
        recordedBalance = 80_000L,
        isLocked = false,
        createdAt = 1_000L
    )

    private val sampleUser = UserSession(
        uid = "admin-1",
        email = "admin@fundcircle.app",
        displayName = "Admin User",
        photoUrl = null,
        idToken = "token",
        activeCircleId = testFundId
    )

    private val circleFlow = MutableStateFlow(sampleCircle)
    private val membersFlow = MutableStateFlow(listOf(sampleMember))
    private val userSessionFlow = MutableStateFlow<UserSession?>(sampleUser)

    private lateinit var viewModel: RecordTransactionViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        every { observeCircleUseCase(testFundId) } returns circleFlow
        every { observeCircleMembersUseCase(testFundId) } returns membersFlow
        every { authRepository.userSession } returns userSessionFlow

        val savedStateHandle = SavedStateHandle(mapOf(RecordTransactionViewModel.KEY_FUND_ID to testFundId))
        viewModel = RecordTransactionViewModel(
            savedStateHandle = savedStateHandle,
            observeCircleUseCase = observeCircleUseCase,
            observeCircleMembersUseCase = observeCircleMembersUseCase,
            recordDepositUseCase = recordDepositUseCase,
            recordExpenseUseCase = recordExpenseUseCase,
            authRepository = authRepository
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun initialState_loadsMembersAndSetsCurrency() = runTest {
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.currency).isEqualTo(Currency.BDT)
        assertThat(state.members).containsExactly(sampleMember)
        assertThat(state.selectedMember).isEqualTo(sampleMember)
        assertThat(state.mode).isEqualTo(RecordTransactionMode.DEPOSIT)
    }

    @Test
    fun updateAmount_restrictsToDigitsOnly_rejectingDecimalsAndSymbols() = runTest {
        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("100.50"))
        assertThat(viewModel.uiState.value.amountInput).isEqualTo("100")

        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("abc75000xyz"))
        assertThat(viewModel.uiState.value.amountInput).isEqualTo("75000")
    }

    @Test
    fun updateDate_future_setsNoErrorUntilSave() = runTest {
        advanceUntilIdle()
        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("500"))
        viewModel.onAction(RecordTransactionUiAction.UpdateDate(System.currentTimeMillis() + 86_400_000L))
        assertThat(viewModel.uiState.value.dateError).isNull()

        viewModel.onAction(RecordTransactionUiAction.Submit)
        assertThat(viewModel.uiState.value.dateError)
            .isEqualTo(UiText.StringResource(R.string.new_entry_error_future_date))

        viewModel.onAction(RecordTransactionUiAction.UpdateDate(System.currentTimeMillis() - 100_000L))
        assertThat(viewModel.uiState.value.dateError).isNull()
    }

    @Test
    fun selectMode_keepsAmountDateAndText_clearsErrors() = runTest {
        advanceUntilIdle()
        val yesterday = System.currentTimeMillis() - 86_400_000L
        viewModel.onAction(RecordTransactionUiAction.SelectMode(RecordTransactionMode.EXPENSE))
        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("5000"))
        viewModel.onAction(RecordTransactionUiAction.UpdateDate(yesterday))
        viewModel.onAction(RecordTransactionUiAction.UpdateDescription("ab"))
        viewModel.onAction(RecordTransactionUiAction.Submit)
        assertThat(viewModel.uiState.value.descriptionError).isNotNull()

        viewModel.onAction(RecordTransactionUiAction.SelectMode(RecordTransactionMode.DEPOSIT))
        viewModel.onAction(RecordTransactionUiAction.SelectMode(RecordTransactionMode.EXPENSE))

        val state = viewModel.uiState.value
        assertThat(state.amountInput).isEqualTo("5000")
        assertThat(state.dateEpochMs).isEqualTo(yesterday)
        assertThat(state.description).isEqualTo("ab")
        assertThat(listOf(state.amountError, state.dateError, state.descriptionError, state.memberError, state.generalError))
            .containsExactly(null, null, null, null, null)
    }

    @Test
    fun submit_emptyAmount_showsAmountError() = runTest {
        advanceUntilIdle()

        viewModel.onAction(RecordTransactionUiAction.UpdateAmount(""))
        viewModel.onAction(RecordTransactionUiAction.Submit)

        assertThat(viewModel.uiState.value.amountError)
            .isEqualTo(UiText.StringResource(R.string.new_entry_error_amount))

        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("0"))
        viewModel.onAction(RecordTransactionUiAction.Submit)

        assertThat(viewModel.uiState.value.amountError)
            .isEqualTo(UiText.StringResource(R.string.new_entry_error_amount))
    }

    @Test
    fun submitDeposit_success_callsRecordDepositUseCase_andEmitsEffects() = runTest {
        advanceUntilIdle()

        coEvery { recordDepositUseCase(any(), any(), any()) } returns Result.success(WriteStatus.SYNCED)
        coEvery { recordDepositUseCase(any(), any()) } returns Result.success(WriteStatus.SYNCED)

        viewModel.uiEffect.test {
            viewModel.onAction(RecordTransactionUiAction.UpdateAmount("50000"))
            viewModel.onAction(RecordTransactionUiAction.SelectMember(sampleMember))
            viewModel.onAction(RecordTransactionUiAction.SelectPaymentMethod(PaymentMethod.BANK_TRANSFER))
            viewModel.onAction(RecordTransactionUiAction.UpdateNote("Tranche 1"))
            viewModel.onAction(RecordTransactionUiAction.Submit)
            advanceUntilIdle()

            val snackbarEffect = awaitItem()
            assertThat(snackbarEffect).isInstanceOf(RecordTransactionUiEffect.ShowSnackbar::class.java)

            val savedEffect = awaitItem()
            assertThat(savedEffect).isEqualTo(RecordTransactionUiEffect.TransactionSaved)
        }

        assertThat(viewModel.uiState.value.isSubmitting).isFalse()
    }

    @Test
    fun submit_shortWhatFor_showsWhatForError() = runTest {
        advanceUntilIdle()

        viewModel.onAction(RecordTransactionUiAction.SelectMode(RecordTransactionMode.EXPENSE))
        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("12000"))
        viewModel.onAction(RecordTransactionUiAction.UpdateDescription("ab")) // 2 chars
        viewModel.onAction(RecordTransactionUiAction.Submit)

        assertThat(viewModel.uiState.value.descriptionError)
            .isEqualTo(UiText.StringResource(R.string.new_entry_error_what_for_short))
    }

    @Test
    fun submitExpense_success_callsRecordExpenseUseCase_andEmitsEffects() = runTest {
        advanceUntilIdle()

        coEvery { recordExpenseUseCase(any(), any(), any()) } returns Result.success(WriteStatus.SYNCED)
        coEvery { recordExpenseUseCase(any(), any()) } returns Result.success(WriteStatus.SYNCED)

        viewModel.uiEffect.test {
            viewModel.onAction(RecordTransactionUiAction.SelectMode(RecordTransactionMode.EXPENSE))
            viewModel.onAction(RecordTransactionUiAction.UpdateAmount("25000"))
            viewModel.onAction(RecordTransactionUiAction.SelectCategory(ExpenseCategory.OFFICE_AND_ADMINISTRATION))
            viewModel.onAction(RecordTransactionUiAction.UpdateDescription("Office printing papers"))
            viewModel.onAction(RecordTransactionUiAction.UpdatePaidBy("Apex Paper Mills"))
            viewModel.onAction(RecordTransactionUiAction.SelectPaymentMethod(PaymentMethod.CASH))
            viewModel.onAction(RecordTransactionUiAction.Submit)
            advanceUntilIdle()

            val snackbarEffect = awaitItem()
            assertThat(snackbarEffect).isInstanceOf(RecordTransactionUiEffect.ShowSnackbar::class.java)

            val savedEffect = awaitItem()
            assertThat(savedEffect).isEqualTo(RecordTransactionUiEffect.TransactionSaved)
        }

        assertThat(viewModel.uiState.value.isSubmitting).isFalse()
    }

    @Test
    fun dismiss_emitsDismissSheetEffect() = runTest {
        viewModel.uiEffect.test {
            viewModel.onAction(RecordTransactionUiAction.Dismiss)
            val effect = awaitItem()
            assertThat(effect).isEqualTo(RecordTransactionUiEffect.DismissSheet)
        }
    }

    @Test
    fun initialize_withNewFundId_reloadsCircleAndMembers() = runTest {
        val newFundId = "fund-999"
        val newMember = sampleMember.copy(userId = "user-999", name = "New Member")
        val newCircle = sampleCircle.copy(id = newFundId, currency = Currency.USD)

        every { observeCircleUseCase(newFundId) } returns MutableStateFlow(newCircle)
        every { observeCircleMembersUseCase(newFundId) } returns MutableStateFlow(listOf(newMember))

        viewModel.onAction(RecordTransactionUiAction.Initialize(newFundId))
        advanceUntilIdle()

        assertThat(viewModel.fundId).isEqualTo(newFundId)
        assertThat(viewModel.uiState.value.currency).isEqualTo(Currency.USD)
        assertThat(viewModel.uiState.value.members).containsExactly(newMember)
        assertThat(viewModel.uiState.value.selectedMember).isEqualTo(newMember)
    }

    @Test
    fun submit_whenCircleIsLocked_setsGeneralError() = runTest {
        advanceUntilIdle()

        circleFlow.value = sampleCircle.copy(isLocked = true)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.isCircleLocked).isTrue()

        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("50000"))
        viewModel.onAction(RecordTransactionUiAction.Submit)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.generalError)
            .isEqualTo(UiText.StringResource(R.string.home_locked))
    }

    @Test
    fun initialize_withExpenseModeOnSameFund_switchesModeAndResetsTransientFields() = runTest {
        advanceUntilIdle()

        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("5000"))
        viewModel.onAction(RecordTransactionUiAction.UpdateNote("Previous note"))
        viewModel.onAction(RecordTransactionUiAction.UpdateDescription("ab"))
        viewModel.onAction(RecordTransactionUiAction.SelectMode(RecordTransactionMode.EXPENSE))
        viewModel.onAction(RecordTransactionUiAction.Submit) // triggers descriptionError

        viewModel.onAction(
            RecordTransactionUiAction.Initialize(
                fundId = testFundId,
                initialMode = RecordTransactionMode.EXPENSE
            )
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(viewModel.fundId).isEqualTo(testFundId)
        assertThat(state.mode).isEqualTo(RecordTransactionMode.EXPENSE)
        assertThat(state.amountInput).isEmpty()
        assertThat(state.note).isEmpty()
        assertThat(state.description).isEmpty()
        assertThat(state.paidBy).isEmpty()
        assertThat(state.descriptionError).isNull()
        assertThat(state.amountError).isNull()
    }

    @Test
    fun initialize_againWithSameSessionKey_afterRotation_keepsFormInput() = runTest {
        advanceUntilIdle()
        viewModel.onAction(RecordTransactionUiAction.Initialize(testFundId, sessionKey = "sheet-1"))
        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("7500"))
        viewModel.onAction(RecordTransactionUiAction.UpdateNote("Half of March"))

        // Activity recreation re-runs the sheet's LaunchedEffect with the saved key.
        viewModel.onAction(RecordTransactionUiAction.Initialize(testFundId, sessionKey = "sheet-1"))
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.amountInput).isEqualTo("7500")
        assertThat(viewModel.uiState.value.note).isEqualTo("Half of March")
    }

    @Test
    fun initialize_withNewSessionKey_resetsEveryFieldIncludingSelections() = runTest {
        val secondMember = sampleMember.copy(userId = "mem-2", memberId = "FC-002", name = "Second")
        membersFlow.value = listOf(sampleMember, secondMember)
        advanceUntilIdle()
        viewModel.onAction(RecordTransactionUiAction.Initialize(testFundId, sessionKey = "sheet-1"))
        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("7500"))
        viewModel.onAction(RecordTransactionUiAction.SelectMember(secondMember))
        viewModel.onAction(RecordTransactionUiAction.SelectPaymentMethod(PaymentMethod.BANK_TRANSFER))
        viewModel.onAction(RecordTransactionUiAction.SelectCategory(ExpenseCategory.TRAVEL_AND_TRANSPORTATION))

        viewModel.onAction(RecordTransactionUiAction.Initialize(testFundId, sessionKey = "sheet-2"))
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.amountInput).isEmpty()
        assertThat(state.selectedMember).isEqualTo(sampleMember)
        assertThat(state.paymentMethod).isEqualTo(PaymentMethod.CASH)
        assertThat(state.category).isEqualTo(ExpenseCategory.OFFICE_AND_ADMINISTRATION)
    }

    @Test
    fun submit_twice_writesOnce() = runTest {
        advanceUntilIdle()
        coEvery { recordDepositUseCase(any(), any(), any()) } returns Result.success(WriteStatus.SYNCED)

        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("50000"))
        viewModel.onAction(RecordTransactionUiAction.Submit)
        viewModel.onAction(RecordTransactionUiAction.Submit)
        advanceUntilIdle()

        coVerify(exactly = 1) { recordDepositUseCase(any(), any(), any()) }
    }

    @Test
    fun initialize_whileASaveIsInFlight_doesNotReEnableSubmit() = runTest {
        advanceUntilIdle()
        val gate = CompletableDeferred<Result<WriteStatus>>()
        coEvery { recordDepositUseCase(any(), any(), any()) } coAnswers { gate.await() }

        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("50000"))
        viewModel.onAction(RecordTransactionUiAction.Submit)
        advanceUntilIdle()
        viewModel.onAction(RecordTransactionUiAction.Initialize(testFundId, sessionKey = "sheet-9"))

        assertThat(viewModel.uiState.value.isSubmitting).isTrue()
        gate.complete(Result.success(WriteStatus.SYNCED))
        advanceUntilIdle()
    }

    @Test
    fun deposit_isSavedWithPlainName() = runTest {
        advanceUntilIdle()
        val saved = slot<Deposit>()
        coEvery { recordDepositUseCase(any(), capture(saved), any()) } returns Result.success(WriteStatus.SYNCED)

        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("500"))
        viewModel.onAction(RecordTransactionUiAction.Submit)
        advanceUntilIdle()

        assertThat(saved.captured.memberName).isEqualTo("Rahim Uddin")
    }

    @Test
    fun saved_deposit_saysDepositSaved() = runTest {
        advanceUntilIdle()
        coEvery { recordDepositUseCase(any(), any(), any()) } returns Result.success(WriteStatus.SYNCED)
        viewModel.uiEffect.test {
            viewModel.onAction(RecordTransactionUiAction.UpdateAmount("500"))
            viewModel.onAction(RecordTransactionUiAction.Submit)
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(
                RecordTransactionUiEffect.ShowSnackbar(UiText.StringResource(R.string.new_entry_saved_deposit))
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun saved_pending_saysWaitingToSync() = runTest {
        advanceUntilIdle()
        coEvery { recordDepositUseCase(any(), any(), any()) } returns Result.success(WriteStatus.PENDING_SYNC)
        viewModel.uiEffect.test {
            viewModel.onAction(RecordTransactionUiAction.UpdateAmount("500"))
            viewModel.onAction(RecordTransactionUiAction.Submit)
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(
                RecordTransactionUiEffect.ShowSnackbar(UiText.StringResource(R.string.new_entry_saved_pending))
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun failure_network_saysCouldNotSave() = runTest {
        advanceUntilIdle()
        coEvery { recordDepositUseCase(any(), any(), any()) } returns Result.failure(FundCircleError.Network.Timeout)

        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("500"))
        viewModel.onAction(RecordTransactionUiAction.Submit)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.generalError).isEqualTo(UiText.StringResource(R.string.new_entry_error_save))
    }

    @Test
    fun failure_unknown_neverShowsRawMessage() = runTest {
        advanceUntilIdle()
        coEvery { recordDepositUseCase(any(), any(), any()) } returns Result.failure(RuntimeException("boom"))

        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("500"))
        viewModel.onAction(RecordTransactionUiAction.Submit)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.generalError).isEqualTo(UiText.StringResource(R.string.new_entry_error_save))
    }

    @Test
    fun typingIntoAFullTextField_isRefused_andKeepsItsLastCharacter() = runTest {
        advanceUntilIdle()
        val fullText = "a".repeat(NewEntry.MAX_TEXT - 1) + "z"
        val fullPaidBy = "a".repeat(NewEntry.MAX_PAID_BY - 1) + "z"
        viewModel.onAction(RecordTransactionUiAction.UpdateNote(fullText))
        viewModel.onAction(RecordTransactionUiAction.UpdateDescription(fullText))
        viewModel.onAction(RecordTransactionUiAction.UpdatePaidBy(fullPaidBy))

        // A keystroke in the middle of each full field.
        viewModel.onAction(RecordTransactionUiAction.UpdateNote("X$fullText"))
        viewModel.onAction(RecordTransactionUiAction.UpdateDescription("X$fullText"))
        viewModel.onAction(RecordTransactionUiAction.UpdatePaidBy("X$fullPaidBy"))

        val state = viewModel.uiState.value
        assertThat(state.note).isEqualTo(fullText)
        assertThat(state.description).isEqualTo(fullText)
        assertThat(state.paidBy).isEqualTo(fullPaidBy)
    }

    @Test
    fun lockChange_clearsTheLockedError() = runTest {
        advanceUntilIdle()
        // Saved while this device still thought the circle was open; the server refused it.
        coEvery { recordDepositUseCase(any(), any(), any()) } returns Result.failure(FundCircleError.Business.CircleLocked)
        coEvery { recordDepositUseCase(any(), any()) } returns Result.failure(FundCircleError.Business.CircleLocked)
        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("500"))
        viewModel.onAction(RecordTransactionUiAction.Submit)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.generalError).isEqualTo(UiText.StringResource(R.string.home_locked))

        // The lock arrives: the locked line says it, so the error doesn't say it again.
        circleFlow.value = sampleCircle.copy(isLocked = true)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.generalError).isNull()

        // Unlocked: nothing stale is left, and Save is on.
        circleFlow.value = sampleCircle.copy(isLocked = false)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.generalError).isNull()
        assertThat(viewModel.uiState.value.isCircleLocked).isFalse()
    }

    @Test
    fun lockChange_keepsAnErrorAboutSomethingElse() = runTest {
        advanceUntilIdle()
        coEvery { recordDepositUseCase(any(), any(), any()) } returns Result.failure(RuntimeException("boom"))
        coEvery { recordDepositUseCase(any(), any()) } returns Result.failure(RuntimeException("boom"))
        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("500"))
        viewModel.onAction(RecordTransactionUiAction.Submit)
        advanceUntilIdle()
        val other = viewModel.uiState.value.generalError
        assertThat(other).isNotNull()

        circleFlow.value = sampleCircle.copy(isLocked = true)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.generalError).isEqualTo(other)
    }

    @Test
    fun aSaveRefusedAsLocked_afterTheLockArrived_saysItOnce() = runTest {
        advanceUntilIdle()
        // The usual order: the circle's listener reports the lock while the save is still in flight.
        val answer = CompletableDeferred<Result<WriteStatus>>()
        coEvery { recordDepositUseCase(any(), any(), any()) } coAnswers { answer.await() }
        coEvery { recordDepositUseCase(any(), any()) } coAnswers { answer.await() }
        viewModel.onAction(RecordTransactionUiAction.UpdateAmount("500"))
        viewModel.onAction(RecordTransactionUiAction.Submit)
        advanceUntilIdle()

        circleFlow.value = sampleCircle.copy(isLocked = true)
        advanceUntilIdle()
        answer.complete(Result.failure(FundCircleError.Business.CircleLocked))
        advanceUntilIdle()

        // The locked line already says it; the error line doesn't repeat it.
        assertThat(viewModel.uiState.value.isCircleLocked).isTrue()
        assertThat(viewModel.uiState.value.generalError).isNull()
        assertThat(viewModel.uiState.value.isSubmitting).isFalse()
    }
}

