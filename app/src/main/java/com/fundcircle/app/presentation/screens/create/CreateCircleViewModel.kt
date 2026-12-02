package com.fundcircle.app.presentation.screens.create

import androidx.lifecycle.viewModelScope
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.usecase.CreateCircleUseCase
import com.fundcircle.app.domain.usecase.SetActiveCircleUseCase
import com.fundcircle.app.presentation.common.BaseViewModel
import com.fundcircle.app.presentation.common.limitedEdit
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CreateCircleViewModel @Inject constructor(
    private val createCircleUseCase: CreateCircleUseCase,
    private val setActiveCircleUseCase: SetActiveCircleUseCase,
    networkMonitor: NetworkMonitor
) : BaseViewModel<CreateCircleUiState, CreateCircleUiAction, CreateCircleUiEffect>(CreateCircleUiState()) {

    init {
        networkMonitor.isOnline
            .onEach { isOnline -> setState { copy(isOffline = !isOnline) } }
            .launchIn(viewModelScope)
    }

    override fun onAction(action: CreateCircleUiAction) {
        when (action) {
            // Typing clears that row's message; a new one appears only on Create circle.
            is CreateCircleUiAction.NameChanged -> setState { copy(name = limitedEdit(name, action.name, MAX_NAME), nameError = null, generalError = null) }
            is CreateCircleUiAction.CurrencySelected -> setState { copy(currency = action.currency) }
            is CreateCircleUiAction.DescriptionChanged -> setState { copy(description = limitedEdit(description, action.description, MAX_DESCRIPTION), descriptionError = null) }
            is CreateCircleUiAction.CreateClicked -> handleCreateClicked()
            is CreateCircleUiAction.BackClicked -> sendEffect(CreateCircleUiEffect.NavigateBack)
            CreateCircleUiAction.OpenCurrencySheet -> setState { copy(showCurrencySheet = true) }
            CreateCircleUiAction.DismissCurrencySheet -> setState { copy(showCurrencySheet = false) }
        }
    }

    private fun handleCreateClicked() {
        val currentState = uiState.value
        if (currentState.isLoading) return
        val trimmedName = currentState.name.trim()

        val nameError = UiText.StringResource(R.string.new_circle_error_name).takeIf { trimmedName.length !in MIN_NAME..MAX_NAME }
        val descriptionError = UiText.StringResource(R.string.new_circle_error_description).takeIf { currentState.description.length > MAX_DESCRIPTION }
        if (nameError != null || descriptionError != null) {
            setState { copy(nameError = nameError, descriptionError = descriptionError) }
            return
        }

        setState { copy(isLoading = true, generalError = null) }
        viewModelScope.launch {
            createCircleUseCase(
                name = trimmedName,
                currency = currentState.currency,
                description = currentState.description.trim().ifBlank { null }
            ).fold(
                onSuccess = { fundId ->
                    setActiveCircleUseCase(fundId)
                    setState { copy(isLoading = false) }
                    sendEffect(CreateCircleUiEffect.NavigateToDashboard(fundId))
                },
                onFailure = { error ->
                    val message = when (error) {
                        is FundCircleError.Business.CircleLimitReached -> R.string.circle_error_limit_reached
                        is FundCircleError.Validation.InvalidName -> R.string.new_circle_error_name
                        is FundCircleError.Validation.DescriptionTooLong -> R.string.new_circle_error_description
                        is FundCircleError.Network -> R.string.auth_error_network
                        else -> R.string.new_circle_error_create
                    }
                    setState { copy(isLoading = false, generalError = UiText.StringResource(message)) }
                }
            )
        }
    }

    companion object {
        const val MIN_NAME = 3
        const val MAX_NAME = 50
        const val MAX_DESCRIPTION = 250
    }
}
