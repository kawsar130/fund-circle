package com.fundcircle.app.presentation.screens.account

import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleInDeletion
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.DeletionCase
import com.fundcircle.app.presentation.common.UiAction
import com.fundcircle.app.presentation.common.UiEffect
import com.fundcircle.app.presentation.common.UiState

/** Delete account (account deletion design): what happens to each circle, then delete. */
data class DeleteAccountUiState(
    val isLoading: Boolean = true,
    /** The circles couldn't be loaded; Try again loads them again. */
    val loadError: UiText? = null,
    val circles: List<CircleInDeletion> = emptyList(),
    /** Circle id to the member chosen to take over. */
    val chosenAdmins: Map<String, CircleMember> = emptyMap(),
    /** The circle whose new admin is being picked. */
    val pickingFor: String? = null,
    val showConfirm: Boolean = false,
    /**
     * Google is being asked for a fresh sign-in. Held here, not sent as a one-off effect, so a screen
     * made afresh (rotation) asks again instead of dropping the request, and a second tap asks nothing.
     */
    val awaitingSignIn: Boolean = false,
    val isDeleting: Boolean = false,
    /** Why the last attempt didn't finish; Delete tries again. */
    val error: UiText? = null,
    val isOffline: Boolean = false
) : UiState {
    val needsNewAdmin: List<CircleInDeletion> get() = circles.filter { it.case == DeletionCase.HAND_OVER }

    val canDelete: Boolean
        get() = !isLoading && loadError == null && !isOffline && !isDeleting && !awaitingSignIn &&
            needsNewAdmin.all { chosenAdmins[it.circle.id] != null }
}

sealed interface DeleteAccountUiAction : UiAction {
    data class PickAdmin(val fundId: String) : DeleteAccountUiAction
    data class AdminChosen(val member: CircleMember) : DeleteAccountUiAction
    data object DismissPicker : DeleteAccountUiAction
    data object DeleteClicked : DeleteAccountUiAction
    data object DismissConfirm : DeleteAccountUiAction
    data object ConfirmClicked : DeleteAccountUiAction
    data class SignedIn(val idToken: String) : DeleteAccountUiAction
    data object SignInCancelled : DeleteAccountUiAction
    /** Google couldn't give a fresh sign-in, for the reason given. */
    data class SignInFailed(val reason: UiText) : DeleteAccountUiAction
    data object RetryLoad : DeleteAccountUiAction
    data object Back : DeleteAccountUiAction
}

sealed interface DeleteAccountUiEffect : UiEffect {
    data object AccountDeleted : DeleteAccountUiEffect
    data object NavigateBack : DeleteAccountUiEffect
}
