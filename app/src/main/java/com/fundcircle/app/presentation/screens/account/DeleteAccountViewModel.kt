package com.fundcircle.app.presentation.screens.account

import androidx.lifecycle.viewModelScope
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.repository.LocalDataEraser
import com.fundcircle.app.domain.usecase.DeleteAccountUseCase
import com.fundcircle.app.domain.usecase.LoadDeletionPlanUseCase
import com.fundcircle.app.presentation.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DeleteAccountViewModel @Inject constructor(
    private val loadDeletionPlan: LoadDeletionPlanUseCase,
    private val deleteAccount: DeleteAccountUseCase,
    private val localDataEraser: LocalDataEraser,
    networkMonitor: NetworkMonitor
) : BaseViewModel<DeleteAccountUiState, DeleteAccountUiAction, DeleteAccountUiEffect>(DeleteAccountUiState()) {

    init {
        load()
        viewModelScope.launch { networkMonitor.isOnline.collect { online -> setState { copy(isOffline = !online) } } }
    }

    override fun onAction(action: DeleteAccountUiAction) {
        when (action) {
            is DeleteAccountUiAction.PickAdmin -> setState { copy(pickingFor = action.fundId) }
            is DeleteAccountUiAction.AdminChosen -> setState {
                val fundId = pickingFor ?: return@setState this
                copy(chosenAdmins = chosenAdmins + (fundId to action.member), pickingFor = null)
            }
            DeleteAccountUiAction.DismissPicker -> setState { copy(pickingFor = null) }
            DeleteAccountUiAction.DeleteClicked -> setState { if (canDelete) copy(showConfirm = true) else this }
            DeleteAccountUiAction.DismissConfirm -> setState { copy(showConfirm = false) }
            DeleteAccountUiAction.ConfirmClicked -> {
                setState { copy(showConfirm = false) }
                sendEffect(DeleteAccountUiEffect.RequestSignIn)
            }
            is DeleteAccountUiAction.SignedIn -> delete(action.idToken)
            DeleteAccountUiAction.SignInCancelled -> Unit // Nothing has changed: the run starts with the sign-in.
            DeleteAccountUiAction.RetryLoad -> load()
            DeleteAccountUiAction.Back -> if (!uiState.value.isDeleting) sendEffect(DeleteAccountUiEffect.NavigateBack)
        }
    }

    private fun load() {
        setState { copy(isLoading = true, loadError = null) }
        viewModelScope.launch {
            loadDeletionPlan().fold(
                onSuccess = { plan -> setState { copy(isLoading = false, circles = plan) } },
                onFailure = { setState { copy(isLoading = false, loadError = UiText.StringResource(R.string.delete_account_load_failed)) } }
            )
        }
    }

    private fun delete(idToken: String) {
        if (uiState.value.isDeleting) return
        setState { copy(isDeleting = true, error = null) }
        viewModelScope.launch {
            deleteAccount(idToken, uiState.value.chosenAdmins).fold(
                onSuccess = {
                    // The account is gone: clear what the phone kept of it. Best-effort; the app restarts next.
                    runCatching { localDataEraser.eraseCachedData() }
                    sendEffect(DeleteAccountUiEffect.AccountDeleted)
                },
                onFailure = {
                    setState { copy(isDeleting = false, error = UiText.StringResource(R.string.delete_account_failed)) }
                    // What is left may have changed (a circle already left, a new admin already set).
                    refreshPlan()
                }
            )
        }
    }

    private suspend fun refreshPlan() {
        loadDeletionPlan().onSuccess { plan -> setState { copy(circles = plan) } }
    }
}
