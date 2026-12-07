package com.fundcircle.app.presentation.screens.yourcircles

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

data class YourCirclesUiState(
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

sealed interface YourCirclesUiAction : UiAction {
    data class CircleSelected(val fundId: String) : YourCirclesUiAction
    data object CreateCircleClicked : YourCirclesUiAction
    data object RefreshTriggered : YourCirclesUiAction
    data object DismissError : YourCirclesUiAction
    data object OpenAccount : YourCirclesUiAction
    data object DismissAccount : YourCirclesUiAction
    /** "Sign out" in the account sheet: asks for confirmation first. */
    data object SignOutClicked : YourCirclesUiAction
    data object DeleteAccountClicked : YourCirclesUiAction
    data object ConfirmSignOut : YourCirclesUiAction
    data object DismissSignOut : YourCirclesUiAction
}

sealed interface YourCirclesUiEffect : UiEffect {
    data class NavigateToHome(val fundId: String) : YourCirclesUiEffect
    data object NavigateToCreateCircle : YourCirclesUiEffect
    data object NavigateToAuth : YourCirclesUiEffect
    data object NavigateToDeleteAccount : YourCirclesUiEffect
    data class ShowSnackbar(val message: UiText) : YourCirclesUiEffect
}
