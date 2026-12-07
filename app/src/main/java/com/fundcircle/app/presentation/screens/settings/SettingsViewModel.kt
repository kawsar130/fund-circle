package com.fundcircle.app.presentation.screens.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.core.theme.ThemePreferenceManager
import com.fundcircle.app.domain.model.MemberNames
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.usecase.LeaveCircleUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleMembersUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleUseCase
import com.fundcircle.app.domain.usecase.TransferAdminOwnershipUseCase
import com.fundcircle.app.domain.usecase.ToggleCircleLockUseCase
import com.fundcircle.app.presentation.common.BaseViewModel
import com.fundcircle.app.presentation.navigation.ScreenRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val observeCircleUseCase: ObserveCircleUseCase,
    private val observeCircleMembersUseCase: ObserveCircleMembersUseCase,
    private val toggleCircleLockUseCase: ToggleCircleLockUseCase,
    private val leaveCircleUseCase: LeaveCircleUseCase,
    private val transferAdminOwnershipUseCase: TransferAdminOwnershipUseCase,
    private val authRepository: AuthRepository,
    private val themePreferenceManager: ThemePreferenceManager,
    private val networkMonitor: NetworkMonitor
) : BaseViewModel<SettingsUiState, SettingsUiAction, SettingsUiEffect>(SettingsUiState()) {

    val fundId: String = savedStateHandle.get<String>(KEY_FUND_ID)
        ?: runCatching { savedStateHandle.toRoute<ScreenRoute.Settings>().fundId }.getOrNull()
        .orEmpty()

    init {
        setState {
            copy(
                fundId = this@SettingsViewModel.fundId,
                appearance = themePreferenceManager.appearance.value
            )
        }
        observeThemePreference()
        observeNetworkState()
        loadSettingsData()
    }

    private fun observeNetworkState() {
        viewModelScope.launch {
            networkMonitor.isOnline.collect { isOnline ->
                setState { copy(isOffline = !isOnline) }
            }
        }
    }

    private fun observeThemePreference() {
        viewModelScope.launch {
            themePreferenceManager.appearance.collect { mode ->
                setState { copy(appearance = mode) }
            }
        }
    }

    private var loadJob: Job? = null

    private fun loadSettingsData() {
        if (fundId.isBlank()) {
            setState { copy(isLoading = false, loadError = UiText.StringResource(R.string.settings_error_loading)) }
            return
        }
        setState { copy(isLoading = true, loadError = null) }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            combine(
                authRepository.userSession,
                observeCircleUseCase(fundId),
                observeCircleMembersUseCase(fundId)
            ) { session, circle, members ->
                val currentUid = session?.uid.orEmpty()
                val currentEmail = session?.email.orEmpty()
                val currentMember = members.firstOrNull { member ->
                    (currentUid.isNotBlank() && member.userId == currentUid) || member.email.equals(currentEmail, ignoreCase = true)
                }
                val isAdmin = (currentUid.isNotBlank() && circle.adminId == currentUid) ||
                    circle.adminEmail.equals(currentEmail, ignoreCase = true)
                // Who can take over: active members other than you.
                val activeMembers = members.filter { member ->
                    member.status == MemberStatus.ACTIVE && member.userId != currentUid && member.userId != currentMember?.userId
                }
                setState {
                    copy(
                        isLoading = false,
                        loadError = null,
                        circle = circle,
                        currentUserId = currentUid,
                        currentMember = currentMember,
                        isAdmin = isAdmin,
                        isCircleLocked = circle.isLocked,
                        activeMembers = activeMembers
                    )
                }
            }.catch {
                setState { copy(isLoading = false, loadError = UiText.StringResource(R.string.settings_error_loading)) }
            }.collect { }
        }
    }

    override fun onAction(action: SettingsUiAction) {
        when (action) {
            SettingsUiAction.NavigateBack -> sendEffect(SettingsUiEffect.NavigateBack)
            SettingsUiAction.Retry -> loadSettingsData()
            SettingsUiAction.ClickMyProfile -> sendEffect(SettingsUiEffect.NavigateToProfile(fundId))
            SettingsUiAction.OpenAppearanceSheet -> setState { copy(showAppearanceSheet = true) }
            SettingsUiAction.DismissAppearanceSheet -> setState { copy(showAppearanceSheet = false) }
            is SettingsUiAction.SetAppearance -> themePreferenceManager.setAppearance(action.mode)
            SettingsUiAction.OpenTransferSheet -> setState { copy(showTransferSheet = true) }
            is SettingsUiAction.ChooseNewAdmin -> setState { copy(showTransferSheet = false, transferTo = action.member) }
            // Closing the sheet keeps a member just chosen: the confirmation asks about them next.
            SettingsUiAction.DismissTransfer -> setState { copy(showTransferSheet = false) }
            SettingsUiAction.ConfirmTransferAdmin -> executeTransferAdmin()
            SettingsUiAction.OpenLockDialog -> setState { copy(lockDialog = if (isCircleLocked) LockDialog.UNLOCK else LockDialog.LOCK) }
            SettingsUiAction.ConfirmToggleCircleLock -> executeToggleLock()
            SettingsUiAction.OpenLeaveDialog -> {
                if (uiState.value.isAdmin) {
                    // The circle always has an admin: hand the role over first (the rule LeaveCircleUseCase keeps).
                    sendEffect(SettingsUiEffect.ShowSnackbar(UiText.StringResource(R.string.settings_leave_admin)))
                } else {
                    setState { copy(showLeaveDialog = true) }
                }
            }
            SettingsUiAction.ConfirmLeaveCircle -> executeLeaveCircle()
            SettingsUiAction.DismissDialogs -> if (!uiState.value.isActionInProgress) {
                setState { copy(showLeaveDialog = false, lockDialog = null, transferTo = null) }
            }
        }
    }

    private fun executeLeaveCircle() {
        val state = uiState.value
        val circle = state.circle ?: return
        if (state.isActionInProgress) return
        // Leaving writes to your own member document, found by uid or email: invited members'
        // documents are keyed by a generated ID, not their Auth UID.
        val member = state.currentMember
        if (member == null) {
            sendEffect(SettingsUiEffect.ShowSnackbar(UiText.StringResource(R.string.settings_error_leave)))
            return
        }
        setState { copy(isActionInProgress = true) }
        viewModelScope.launch {
            val result = leaveCircleUseCase(fundId = fundId, member = member, circle = circle)
            setState { copy(isActionInProgress = false, showLeaveDialog = false) }
            if (result.isSuccess) {
                // Straight to Your circles; this screen and its messages go away with the circle.
                sendEffect(SettingsUiEffect.NavigateToHub)
            } else {
                sendEffect(SettingsUiEffect.ShowSnackbar(UiText.StringResource(R.string.settings_error_leave)))
            }
        }
    }

    private fun executeTransferAdmin() {
        val state = uiState.value
        val circle = state.circle ?: return
        val newAdmin = state.transferTo ?: return
        if (state.isActionInProgress) return
        setState { copy(isActionInProgress = true) }
        viewModelScope.launch {
            val result = transferAdminOwnershipUseCase(
                fundId = fundId,
                // Your member document ID, not your Auth UID: an admin who received the role by
                // transfer was invited by email, so their document and circle.adminId hold a generated ID.
                currentAdminUserId = state.currentMember?.userId ?: state.currentUserId,
                newAdminUserId = newAdmin.userId,
                newAdminEmail = newAdmin.email,
                circle = circle
            )
            if (result.isSuccess) {
                setState { copy(isActionInProgress = false, transferTo = null, isAdmin = false) }
                val name = MemberNames.display(newAdmin.name).ifBlank { newAdmin.email }
                sendEffect(SettingsUiEffect.ShowSnackbar(UiText.StringResource(R.string.settings_transferred, name)))
            } else {
                setState { copy(isActionInProgress = false, transferTo = null) }
                sendEffect(SettingsUiEffect.ShowSnackbar(UiText.StringResource(R.string.settings_error_transfer)))
            }
        }
    }

    private fun executeToggleLock() {
        val state = uiState.value
        if (state.isActionInProgress) return
        // The action the dialog opened with, not the live lock state, which can flip while it is open.
        val lock = (state.lockDialog ?: return) == LockDialog.LOCK
        setState { copy(isActionInProgress = true) }
        viewModelScope.launch {
            val result = toggleCircleLockUseCase(fundId, lock)
            if (result.isSuccess) {
                setState { copy(isActionInProgress = false, lockDialog = null, isCircleLocked = lock) }
                sendEffect(SettingsUiEffect.ShowSnackbar(UiText.StringResource(if (lock) R.string.settings_locked else R.string.settings_unlocked)))
            } else {
                setState { copy(isActionInProgress = false, lockDialog = null) }
                sendEffect(SettingsUiEffect.ShowSnackbar(UiText.StringResource(R.string.settings_error_lock)))
            }
        }
    }

    companion object {
        const val KEY_FUND_ID = "fundId"
    }
}
