package com.fundcircle.app.presentation.screens.members.detail

import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.MemberKyc
import com.fundcircle.app.presentation.common.UiAction
import com.fundcircle.app.presentation.common.UiEffect
import com.fundcircle.app.presentation.common.UiState

/** Member (spec 6.9): one member's totals, deposits, and for the admin their details and actions. */
data class MemberDetailUiState(
    val isLoading: Boolean = true,
    val fundId: String = "",
    val userId: String = "",
    val circle: FundCircle? = null,
    val member: CircleMember? = null,
    val deposits: List<Deposit> = emptyList(),
    val kyc: MemberKyc? = null,
    /** The National ID and nominee details could not be loaded (not the same as none given). */
    val kycFailed: Boolean = false,
    /** Try again on the details is running. */
    val kycLoading: Boolean = false,
    val isNidRevealed: Boolean = false,
    val isAdmin: Boolean = false,
    val isSelf: Boolean = false,
    val selfEmail: String? = null,
    val now: Long = 0L,
    val isOffline: Boolean = false,
    val page: MemberPageContent? = null,
    val pendingAction: MemberAction? = null,
    val isUpdatingStatus: Boolean = false,
    val loadError: UiText? = null,
    /** The member isn't in this circle: no connection advice and nothing to retry. */
    val memberMissing: Boolean = false
) : UiState

sealed interface MemberDetailUiAction : UiAction {
    data class Init(val fundId: String, val userId: String) : MemberDetailUiAction
    data class ClickDeposit(val txId: String) : MemberDetailUiAction
    data object ToggleRevealNid : MemberDetailUiAction
    data object RetryDetails : MemberDetailUiAction
    data object NavigateToProfileEdit : MemberDetailUiAction
    data class RequestStatusChange(val action: MemberAction) : MemberDetailUiAction
    data object ConfirmStatusChange : MemberDetailUiAction
    data object DismissStatusChangeDialog : MemberDetailUiAction
    data object Refresh : MemberDetailUiAction
    data object NavigateBack : MemberDetailUiAction
}

sealed interface MemberDetailUiEffect : UiEffect {
    data class NavigateToTransactionDetail(val fundId: String, val txId: String, val isExpense: Boolean) : MemberDetailUiEffect
    data class NavigateToProfileEdit(val fundId: String) : MemberDetailUiEffect
    data object NavigateBack : MemberDetailUiEffect
    data class ShowSnackbar(val message: UiText) : MemberDetailUiEffect
}
