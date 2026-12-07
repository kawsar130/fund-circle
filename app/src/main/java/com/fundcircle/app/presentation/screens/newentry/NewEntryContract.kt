package com.fundcircle.app.presentation.screens.newentry

import androidx.annotation.StringRes
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.presentation.common.AmountInput
import com.fundcircle.app.presentation.common.UiAction
import com.fundcircle.app.presentation.common.UiEffect
import com.fundcircle.app.presentation.common.UiState

enum class NewEntryMode {
    DEPOSIT,
    EXPENSE
}

data class NewEntryUiState(
    val mode: NewEntryMode = NewEntryMode.DEPOSIT,
    val amountInput: String = "",
    val dateEpochMs: Long = System.currentTimeMillis(),
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    // Deposit specific
    val members: List<CircleMember> = emptyList(),
    val selectedMember: CircleMember? = null,
    val note: String = "",
    // Expense specific
    val category: ExpenseCategory = ExpenseCategory.OFFICE_AND_ADMINISTRATION,
    val description: String = "",
    val paidBy: String = "",
    // Metadata & Validation
    val currency: Currency = Currency.BDT,
    val isCircleLocked: Boolean = false,
    val isSubmitting: Boolean = false,
    val amountError: UiText? = null,
    val dateError: UiText? = null,
    val descriptionError: UiText? = null,
    val memberError: UiText? = null,
    val generalError: UiText? = null
) : UiState {
    /** The amount as a whole number, or null while the field is empty. */
    val amount: Long? get() = AmountInput.toAmount(amountInput)

    /** "Save deposit" or "Save expense". */
    @get:StringRes
    val saveLabel: Int get() = when (mode) {
        NewEntryMode.DEPOSIT -> R.string.new_entry_save_deposit
        NewEntryMode.EXPENSE -> R.string.new_entry_save_expense
    }
}

sealed interface NewEntryUiAction : UiAction {
    /**
     * Opens a fresh form. [sessionKey] identifies one opening of the sheet and survives
     * configuration changes, so re-sending the same key (e.g. after rotation) keeps the
     * user's input; a new key resets the form. A null key always resets.
     */
    data class Open(
        val fundId: String,
        val initialMode: NewEntryMode = NewEntryMode.DEPOSIT,
        val sessionKey: String? = null
    ) : NewEntryUiAction
    data class SelectMode(val mode: NewEntryMode) : NewEntryUiAction
    data class UpdateAmount(val amount: String) : NewEntryUiAction
    data class UpdateDate(val epochMs: Long) : NewEntryUiAction
    data class SelectPaymentMethod(val method: PaymentMethod) : NewEntryUiAction
    // Deposit
    data class SelectMember(val member: CircleMember) : NewEntryUiAction
    data class UpdateNote(val note: String) : NewEntryUiAction
    // Expense
    data class SelectCategory(val category: ExpenseCategory) : NewEntryUiAction
    data class UpdateDescription(val description: String) : NewEntryUiAction
    data class UpdatePaidBy(val paidBy: String) : NewEntryUiAction
    // Submit & Dismiss
    data object Submit : NewEntryUiAction
    data object DismissError : NewEntryUiAction
    data object Dismiss : NewEntryUiAction
}

sealed interface NewEntryUiEffect : UiEffect {
    data class ShowSnackbar(val message: UiText) : NewEntryUiEffect
    data object TransactionSaved : NewEntryUiEffect
    data object DismissSheet : NewEntryUiEffect
}
