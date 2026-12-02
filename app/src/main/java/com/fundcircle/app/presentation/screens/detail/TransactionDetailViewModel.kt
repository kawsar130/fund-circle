package com.fundcircle.app.presentation.screens.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fundcircle.app.R
import com.fundcircle.app.core.common.Clock
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.WriteStatus
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.usecase.ObserveCircleMembersUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleUseCase
import com.fundcircle.app.domain.usecase.ObserveDepositUseCase
import com.fundcircle.app.domain.usecase.ObserveExpenseUseCase
import com.fundcircle.app.domain.usecase.VoidTransactionUseCase
import com.fundcircle.app.presentation.common.BaseViewModel
import com.fundcircle.app.presentation.navigation.ScreenRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

@HiltViewModel
class TransactionDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val observeDepositUseCase: ObserveDepositUseCase,
    private val observeExpenseUseCase: ObserveExpenseUseCase,
    private val observeCircleUseCase: ObserveCircleUseCase,
    private val voidTransactionUseCase: VoidTransactionUseCase,
    private val observeCircleMembersUseCase: ObserveCircleMembersUseCase,
    private val networkMonitor: NetworkMonitor,
    private val authRepository: AuthRepository,
    private val clock: Clock
) : BaseViewModel<TransactionDetailUiState, TransactionDetailUiAction, TransactionDetailUiEffect>(
    TransactionDetailUiState()
) {

    private val navArgs: ScreenRoute.TransactionDetail? = runCatching {
        savedStateHandle.toRoute<ScreenRoute.TransactionDetail>()
    }.getOrNull()

    val fundId: String = navArgs?.fundId
        ?: savedStateHandle.get<String>(KEY_FUND_ID).orEmpty()

    val txId: String = navArgs?.txId
        ?: savedStateHandle.get<String>(KEY_TX_ID).orEmpty()

    val isExpense: Boolean = navArgs?.isExpense
        ?: savedStateHandle.get<Boolean>(KEY_IS_EXPENSE) ?: false

    init {
        setState {
            copy(
                fundId = this@TransactionDetailViewModel.fundId,
                txId = this@TransactionDetailViewModel.txId,
                isExpense = this@TransactionDetailViewModel.isExpense,
                now = clock.now()
            )
        }
        observeNetworkState()
        observeMembers()
        observeCircleAndAuth()
        observeTransactionData()
    }

    override fun onAction(action: TransactionDetailUiAction) {
        when (action) {
            is TransactionDetailUiAction.ClickBack -> {
                sendEffect(TransactionDetailUiEffect.NavigateBack)
            }
            is TransactionDetailUiAction.OpenReverseSheet -> {
                if (uiState.value.isAdmin && !uiState.value.isCircleLocked && !uiState.value.isVoid) {
                    setState { copy(showReverseSheet = true, reverseError = null) }
                }
            }
            is TransactionDetailUiAction.DismissReverseSheet -> {
                if (!uiState.value.isReversing) {
                    setState { copy(showReverseSheet = false, reverseError = null) }
                }
            }
            is TransactionDetailUiAction.CopiedEntryId -> {
                sendEffect(TransactionDetailUiEffect.ShowSnackbar(UiText.StringResource(R.string.entry_id_copied)))
            }
            is TransactionDetailUiAction.ConfirmReversal -> {
                executeReversal(action.reason)
            }
            is TransactionDetailUiAction.DismissError -> {
                setState { copy(errorMessage = null) }
            }
            TransactionDetailUiAction.Retry -> {
                setState { copy(isLoading = true, loadProblem = null, errorMessage = null) }
                observeTransactionData()
            }
        }
    }

    private fun observeMembers() {
        if (fundId.isBlank()) return
        viewModelScope.launch {
            // Members only turn stored emails into names; without them the emails show.
            observeCircleMembersUseCase(fundId)
                .catch { }
                .collectLatest { members -> setState { copy(members = members).withFacts() } }
        }
    }

    private fun TransactionDetailUiState.withFacts(): TransactionDetailUiState {
        val zone = TimeZone.getDefault()
        val locale = Locale.getDefault()
        val facts = when {
            isExpense -> expense?.let { EntryFacts.build(it, members, currency, now, zone, locale) }
            else -> deposit?.let { EntryFacts.build(it, members, currency, now, zone, locale) }
        }
        return copy(facts = facts)
    }

    private fun observeNetworkState() {
        viewModelScope.launch {
            networkMonitor.isOnline.collectLatest { isOnline ->
                setState { copy(isOffline = !isOnline) }
            }
        }
    }

    private fun observeCircleAndAuth() {
        if (fundId.isBlank()) return

        viewModelScope.launch {
            combine(
                observeCircleUseCase(fundId),
                authRepository.userSession
            ) { circle, session ->
                val currentUid = session?.uid.orEmpty()
                val currentEmail = session?.email.orEmpty()
                val isAdmin = (currentUid.isNotBlank() && circle.adminId == currentUid) ||
                    (currentEmail.isNotBlank() && circle.adminEmail.equals(currentEmail, ignoreCase = true))
                val effectiveEmail = currentEmail.ifBlank { circle.adminEmail }
                Triple(circle, isAdmin, effectiveEmail)
            }.catch { /* Ignored, handled in transaction streams */ }
                .collectLatest { (circle, isAdmin, effectiveEmail) ->
                    setState {
                        copy(
                            currency = circle.currency,
                            isAdmin = isAdmin,
                            adminEmail = effectiveEmail,
                            isCircleLocked = circle.isLocked
                        ).withFacts()
                    }
                }
        }
    }

    private var entryJob: Job? = null

    private fun problemFor(error: Throwable): EntryLoadProblem = when (error) {
        is FundCircleError.NotFound -> EntryLoadProblem.NOT_FOUND
        is FundCircleError.Authorization -> EntryLoadProblem.NOT_ALLOWED
        else -> EntryLoadProblem.FAILED
    }

    private fun messageFor(problem: EntryLoadProblem): UiText = UiText.StringResource(
        when (problem) {
            EntryLoadProblem.NOT_FOUND -> R.string.entry_error_not_found
            EntryLoadProblem.NOT_ALLOWED -> R.string.error_not_authorized
            EntryLoadProblem.FAILED -> R.string.entry_error_loading
        }
    )

    /** A failure before the entry was shown fills the screen. */
    private fun TransactionDetailUiState.failedWith(problem: EntryLoadProblem): TransactionDetailUiState =
        copy(isLoading = false, loadProblem = problem, errorMessage = messageFor(problem))

    /** A failure after the entry was shown leaves it on screen and says so once, with Try again. */
    private fun loadFailed(error: Throwable) {
        val problem = problemFor(error)
        if (uiState.value.facts == null) {
            setState { failedWith(problem) }
            return
        }
        setState { copy(isLoading = false, loadProblem = problem) }
        sendEffect(TransactionDetailUiEffect.ShowSnackbar(messageFor(problem), retry = problem == EntryLoadProblem.FAILED))
    }

    private fun observeTransactionData() {
        if (fundId.isBlank() || txId.isBlank()) {
            setState { failedWith(EntryLoadProblem.NOT_FOUND) }
            return
        }

        entryJob?.cancel()
        entryJob = viewModelScope.launch {
            if (isExpense) {
                observeExpenseUseCase(fundId, txId)
                    .catch { error -> loadFailed(error) }
                    .collectLatest { expense ->
                        setState {
                            // Gone after being shown (say, an offline save the server refused): drop it, so the
                            // screen says so and Reverse is no longer offered.
                            if (expense == null) copy(expense = null).withFacts().failedWith(EntryLoadProblem.NOT_FOUND)
                            else copy(isLoading = false, expense = expense, loadProblem = null, errorMessage = null).withFacts()
                        }
                    }
            } else {
                observeDepositUseCase(fundId, txId)
                    .catch { error -> loadFailed(error) }
                    .collectLatest { deposit ->
                        setState {
                            if (deposit == null) copy(deposit = null).withFacts().failedWith(EntryLoadProblem.NOT_FOUND)
                            else copy(isLoading = false, deposit = deposit, loadProblem = null, errorMessage = null).withFacts()
                        }
                    }
            }
        }
    }

    private fun executeReversal(reason: String) {
        val currentState = uiState.value
        if (currentState.isReversing || currentState.isVoid || !currentState.isAdmin || currentState.originalAmount < 1L) {
            return
        }

        viewModelScope.launch {
            setState { copy(isReversing = true) }

            val adminEmail = currentState.adminEmail.ifBlank {
                runCatching { authRepository.userSession.first()?.email }.getOrNull().orEmpty()
            }
            val originalAmount = currentState.originalAmount

            val result = voidTransactionUseCase(
                fundId = fundId,
                isExpense = isExpense,
                transactionId = txId,
                originalAmount = originalAmount,
                voidReason = reason,
                adminEmail = adminEmail
            )

            result.fold(
                onSuccess = { status ->
                    setState { copy(isReversing = false, showReverseSheet = false, reverseError = null) }
                    val message = when (status) {
                        WriteStatus.SYNCED -> R.string.reverse_done
                        WriteStatus.PENDING_SYNC -> R.string.reverse_done_pending
                    }
                    sendEffect(TransactionDetailUiEffect.ShowSnackbar(UiText.StringResource(message)))
                },
                onFailure = { error ->
                    val errorUiText = when (error) {
                        is FundCircleError.Validation.VoidReasonRequired ->
                            UiText.StringResource(R.string.reverse_reason_error)
                        is FundCircleError.Conflict.TransactionAlreadyVoided ->
                            UiText.StringResource(R.string.reverse_error_already_reversed)
                        is FundCircleError.Authorization ->
                            UiText.StringResource(R.string.error_not_authorized)
                        is FundCircleError.Business.CircleLocked ->
                            UiText.StringResource(R.string.reverse_error_locked)
                        is FundCircleError.Network ->
                            UiText.StringResource(R.string.error_network_retry)
                        is FundCircleError.Unexpected ->
                            UiText.StringResource(R.string.error_unexpected)
                        else ->
                            if (!error.message.isNullOrBlank()) {
                                UiText.DynamicString(error.message.orEmpty())
                            } else {
                                UiText.StringResource(R.string.error_unexpected)
                            }
                    }
                    // The sheet stays open with the reason kept; the message shows inside it.
                    setState { copy(isReversing = false, reverseError = errorUiText) }
                }
            )
        }
    }

    companion object {
        const val KEY_FUND_ID = "fundId"
        const val KEY_TX_ID = "txId"
        const val KEY_IS_EXPENSE = "isExpense"
    }
}
