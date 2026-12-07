package com.fundcircle.app.presentation.screens.settings

import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.theme.AppearanceMode
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.presentation.common.UiAction
import com.fundcircle.app.presentation.common.UiEffect
import com.fundcircle.app.presentation.common.UiState

/** Which way the Lock dialog will turn the lock. */
enum class LockDialog { LOCK, UNLOCK }

/** Circle settings (spec 6.12): you, the circle, and for the admin the role and the lock. */
data class SettingsUiState(
    val isLoading: Boolean = true,
    val fundId: String = "",
    val circle: FundCircle? = null,
    val currentMember: CircleMember? = null,
    val currentUserId: String = "",
    val isAdmin: Boolean = false,
    val isCircleLocked: Boolean = false,
    val isOffline: Boolean = false,
    val activeMembers: List<CircleMember> = emptyList(),
    val showAppearanceSheet: Boolean = false,
    val showTransferSheet: Boolean = false,
    val transferTo: CircleMember? = null,
    val showLeaveDialog: Boolean = false,
    /** The Lock dialog, with the action it opened with, so it doesn't flip while the lock saves. */
    val lockDialog: LockDialog? = null,
    val isActionInProgress: Boolean = false,
    val appearance: AppearanceMode = AppearanceMode.SYSTEM,
    val loadError: UiText? = null
) : UiState

sealed interface SettingsUiAction : UiAction {
    data object NavigateBack : SettingsUiAction
    data object Retry : SettingsUiAction
    data object ClickMyDetails : SettingsUiAction
    data object OpenAppearanceSheet : SettingsUiAction
    data object DismissAppearanceSheet : SettingsUiAction
    data class SetAppearance(val mode: AppearanceMode) : SettingsUiAction
    data object OpenTransferSheet : SettingsUiAction
    data class ChooseNewAdmin(val member: CircleMember) : SettingsUiAction
    data object DismissTransfer : SettingsUiAction
    data object ConfirmTransferAdmin : SettingsUiAction
    data object OpenLockDialog : SettingsUiAction
    data object ConfirmToggleCircleLock : SettingsUiAction
    data object OpenLeaveDialog : SettingsUiAction
    data object ConfirmLeaveCircle : SettingsUiAction
    data object DismissDialogs : SettingsUiAction
}

sealed interface SettingsUiEffect : UiEffect {
    data object NavigateBack : SettingsUiEffect
    data object NavigateToYourCircles : SettingsUiEffect
    data class NavigateToMyDetails(val fundId: String) : SettingsUiEffect
    data class ShowSnackbar(val message: UiText) : SettingsUiEffect
}
