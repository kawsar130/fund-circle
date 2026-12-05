package com.fundcircle.app.presentation.screens.hub

import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.UserSession
import com.fundcircle.app.presentation.common.UiAction
import com.fundcircle.app.presentation.common.UiEffect
import com.fundcircle.app.presentation.common.UiState

/** One row on Your circles. */
data class CircleListItem(
    val id: String,
    val name: String,
    val memberCount: Int,
    val isManagedByMe: Boolean,
    val isLocked: Boolean,
    /** Already formatted, such as "৳86,500". */
    val balance: String
)

data class CircleHubUiState(
    val isLoading: Boolean = true,
    val managedCircles: List<FundCircle> = emptyList(),
    val joinedCircles: List<FundCircle> = emptyList(),
    /** Every circle in one list: managed first, then joined, each by name. */
    val circles: List<CircleListItem> = emptyList(),
    val activeCircleId: String? = null,
    val currentUser: UserSession? = null,
    val accountEmail: String? = null,
    val showAccountSheet: Boolean = false,
    val totalCircleCount: Int = 0,
    val isOffline: Boolean = false,
    val errorMessage: UiText? = null,
    val showSignOutConfirm: Boolean = false,
    val isSigningOut: Boolean = false
) : UiState {
    val canCreateMoreCircles: Boolean get() = totalCircleCount < 5
    val isEmpty: Boolean get() = !isLoading && circles.isEmpty()
}

sealed interface CircleHubUiAction : UiAction {
    data class CircleSelected(val fundId: String) : CircleHubUiAction
    data object CreateCircleClicked : CircleHubUiAction
    data object RefreshTriggered : CircleHubUiAction
    data object DismissError : CircleHubUiAction
    data object OpenAccount : CircleHubUiAction
    data object DismissAccount : CircleHubUiAction
    /** "Sign out" in the account sheet: asks for confirmation first. */
    data object SignOutClicked : CircleHubUiAction
    data object DeleteAccountClicked : CircleHubUiAction
    data object ConfirmSignOut : CircleHubUiAction
    data object DismissSignOut : CircleHubUiAction
}

sealed interface CircleHubUiEffect : UiEffect {
    data class NavigateToDashboard(val fundId: String) : CircleHubUiEffect
    data object NavigateToCreateCircle : CircleHubUiEffect
    data object NavigateToAuth : CircleHubUiEffect
    data object NavigateToDeleteAccount : CircleHubUiEffect
    data class ShowSnackbar(val message: UiText) : CircleHubUiEffect
}
