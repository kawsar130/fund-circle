package com.fundcircle.app.presentation.screens.detail

import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.Expense
import com.fundcircle.app.presentation.common.UiAction
import com.fundcircle.app.presentation.common.UiEffect
import com.fundcircle.app.presentation.common.UiState

/**
 * MVI Contract for Screen 06: Transaction Details & Audit Card.
 */
/** Why Entry has nothing to show: the entry is gone, you can't see it, or loading failed. */
enum class EntryLoadProblem { NOT_FOUND, NOT_ALLOWED, FAILED }

data class TransactionDetailUiState(
    val isLoading: Boolean = true,
    val fundId: String = "",
    val txId: String = "",
    val isExpense: Boolean = false,
    val deposit: Deposit? = null,
    val expense: Expense? = null,
    val currency: Currency = Currency.BDT,
    val isAdmin: Boolean = false,
    val adminEmail: String = "",
    val isOffline: Boolean = false,
    val isCircleLocked: Boolean = false,
    val members: List<CircleMember> = emptyList(),
    val now: Long = 0L,
    /** What Entry shows, rebuilt whenever the entry, the members or the currency change. */
    val facts: EntryFactsContent? = null,
    val showReverseSheet: Boolean = false,
    val isReversing: Boolean = false,
    /** Why the last reversal failed, shown inside the Reverse entry sheet. */
    val reverseError: UiText? = null,
    val errorMessage: UiText? = null,
    /**
     * Why loading the entry failed. While the entry is on screen, a later failure leaves it showing,
     * and Retry is offered in a snackbar.
     */
    val loadProblem: EntryLoadProblem? = null
) : UiState {
    val canReverse: Boolean
        get() = isAdmin && !isVoid && !isCircleLocked && facts != null

    val isVoid: Boolean
        get() = if (isExpense) expense?.isVoid == true else deposit?.isVoid == true

    /** True while this transaction exists only on this device (Invariant 5). */
    val isPendingSync: Boolean
        get() = if (isExpense) expense?.isPendingSync == true else deposit?.isPendingSync == true

    val originalAmount: Long
        get() = if (isExpense) expense?.amount ?: 0L else deposit?.amount ?: 0L
}

sealed interface TransactionDetailUiAction : UiAction {
    data object ClickBack : TransactionDetailUiAction
    data object OpenReverseSheet : TransactionDetailUiAction
    data object DismissReverseSheet : TransactionDetailUiAction
    /** The entry ID was copied on a device that shows no confirmation of its own. */
    data object CopiedEntryId : TransactionDetailUiAction
    data class ConfirmReversal(val reason: String) : TransactionDetailUiAction
    data object DismissError : TransactionDetailUiAction
    data object Retry : TransactionDetailUiAction
}

sealed interface TransactionDetailUiEffect : UiEffect {
    data object NavigateBack : TransactionDetailUiEffect
    /** [retry] adds Try again, for a load that failed while the entry was on screen. */
    data class ShowSnackbar(val message: UiText, val retry: Boolean = false) : TransactionDetailUiEffect
}
