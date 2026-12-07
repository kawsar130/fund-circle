package com.fundcircle.app.presentation.screens.members

import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.presentation.common.UiAction
import com.fundcircle.app.presentation.common.UiEffect
import com.fundcircle.app.presentation.common.UiState

/** Add member (spec 6.10): name, Gmail address and phone. Errors show only after Add member is tapped. */
data class AddMemberUiState(
    val fundId: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val nameError: UiText? = null,
    val phoneError: UiText? = null,
    val emailError: UiText? = null,
    val generalError: UiText? = null,
    val isSubmitting: Boolean = false
) : UiState

sealed interface AddMemberUiAction : UiAction {
    /** The sheet opens for [fundId]. A sheet is not a route, so Members passes the circle in. */
    data class Open(val fundId: String) : AddMemberUiAction
    data class NameChanged(val name: String) : AddMemberUiAction
    data class PhoneChanged(val phone: String) : AddMemberUiAction
    data class EmailChanged(val email: String) : AddMemberUiAction
    data object Submit : AddMemberUiAction
}

sealed interface AddMemberUiEffect : UiEffect {
    /** The member was added; [message] is for the host's snackbar. */
    data class MemberAdded(val message: UiText) : AddMemberUiEffect
}
