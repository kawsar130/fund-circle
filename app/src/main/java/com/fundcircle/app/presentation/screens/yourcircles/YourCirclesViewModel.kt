package com.fundcircle.app.presentation.screens.yourcircles

import androidx.lifecycle.viewModelScope
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.usecase.ObserveAuthStateUseCase
import com.fundcircle.app.domain.usecase.ObserveUserCirclesUseCase
import com.fundcircle.app.domain.usecase.SetActiveCircleUseCase
import com.fundcircle.app.domain.usecase.SignOutUseCase
import com.fundcircle.app.presentation.common.BaseViewModel
import com.fundcircle.app.presentation.common.MoneyText
import com.fundcircle.app.presentation.common.toUiText
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@HiltViewModel
class YourCirclesViewModel @Inject constructor(
    private val observeUserCirclesUseCase: ObserveUserCirclesUseCase,
    private val observeAuthStateUseCase: ObserveAuthStateUseCase,
    private val setActiveCircleUseCase: SetActiveCircleUseCase,
    private val networkMonitor: NetworkMonitor,
    private val signOutUseCase: SignOutUseCase
) : BaseViewModel<YourCirclesUiState, YourCirclesUiAction, YourCirclesUiEffect>(YourCirclesUiState()) {

    private var observeJob: Job? = null

    init {
        observeConnectivity(networkMonitor) { offline -> copy(isOffline = offline) }
        observeCirclesAndSession()
    }

    private fun observeCirclesAndSession() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            setState { copy(isLoading = true, errorMessage = null) }
            combine(
                observeUserCirclesUseCase(),
                observeAuthStateUseCase()
            ) { circles, userSession ->
                val currentUserId = userSession?.uid.orEmpty()
                val currentEmail = userSession?.email.orEmpty()
                // Admin is matched by UID (creator) or email (after an ownership transfer).
                val (managed, joined) = circles.partition {
                    (currentUserId.isNotBlank() && it.adminId == currentUserId) ||
                        (currentEmail.isNotBlank() && it.adminEmail.equals(currentEmail, ignoreCase = true))
                }
                Triple(managed, joined, userSession)
            }.catch { error ->
                val errorUiText = error.toUiText(fallback = R.string.your_circles_error_loading)
                setState {
                    copy(
                        isLoading = false,
                        errorMessage = errorUiText
                    )
                }
            }.collectLatest { (managed, joined, userSession) ->
                setState {
                    copy(
                        isLoading = false,
                        managedCircles = managed,
                        joinedCircles = joined,
                        circles = managed.sortedBy { it.name.lowercase() }.map { it.toListItem(isManagedByMe = true) } +
                            joined.sortedBy { it.name.lowercase() }.map { it.toListItem(isManagedByMe = false) },
                        accountEmail = userSession?.email,
                        totalCircleCount = managed.size + joined.size,
                        activeCircleId = userSession?.activeCircleId,
                        currentUser = userSession
                    )
                }
            }
        }
    }

    override fun onAction(action: YourCirclesUiAction) {
        when (action) {
            is YourCirclesUiAction.CircleSelected -> handleCircleSelected(action.fundId)
            is YourCirclesUiAction.CreateCircleClicked -> handleCreateCircleClicked()
            is YourCirclesUiAction.RefreshTriggered -> observeCirclesAndSession()
            is YourCirclesUiAction.DismissError -> setState { copy(errorMessage = null) }
            is YourCirclesUiAction.OpenAccount -> setState { copy(showAccountSheet = true) }
            is YourCirclesUiAction.DismissAccount -> setState { copy(showAccountSheet = false) }
            is YourCirclesUiAction.SignOutClicked -> setState { copy(showAccountSheet = false, showSignOutConfirm = true) }
            is YourCirclesUiAction.DeleteAccountClicked -> {
                setState { copy(showAccountSheet = false) }
                sendEffect(YourCirclesUiEffect.NavigateToDeleteAccount)
            }
            is YourCirclesUiAction.DismissSignOut -> setState { copy(showSignOutConfirm = false, showUnsyncedWarning = false) }
            is YourCirclesUiAction.ConfirmSignOut -> handleSignOut(evenIfUnsynced = false)
            is YourCirclesUiAction.SignOutAnyway -> handleSignOut(evenIfUnsynced = true)
        }
    }

    private fun handleSignOut(evenIfUnsynced: Boolean) {
        if (uiState.value.isSigningOut) return
        setState { copy(isSigningOut = true) }
        viewModelScope.launch {
            val result = signOutUseCase(evenIfUnsynced = evenIfUnsynced)
            val unsynced = result.exceptionOrNull() == FundCircleError.Business.UnsyncedChanges
            setState { copy(isSigningOut = false, showSignOutConfirm = false, showUnsyncedWarning = unsynced) }
            if (result.isSuccess) {
                sendEffect(YourCirclesUiEffect.SignedOut)
            } else if (!unsynced) {
                sendEffect(YourCirclesUiEffect.ShowSnackbar(UiText.StringResource(R.string.your_circles_sign_out_failed)))
            }
        }
    }

    private fun handleCircleSelected(fundId: String) {
        viewModelScope.launch {
            setActiveCircleUseCase(fundId)
            sendEffect(YourCirclesUiEffect.NavigateToHome(fundId))
        }
    }

    private fun handleCreateCircleClicked() {
        if (uiState.value.canCreateMoreCircles) {
            sendEffect(YourCirclesUiEffect.NavigateToCreateCircle)
        } else {
            sendEffect(
                YourCirclesUiEffect.ShowSnackbar(
                    UiText.StringResource(R.string.your_circles_limit_reached_toast)
                )
            )
        }
    }
}

private fun FundCircle.toListItem(isManagedByMe: Boolean) = CircleListItem(
    id = id,
    name = name,
    memberCount = memberCount,
    isManagedByMe = isManagedByMe,
    isLocked = isLocked,
    balance = MoneyText.plain(recordedBalance, currency)
)
