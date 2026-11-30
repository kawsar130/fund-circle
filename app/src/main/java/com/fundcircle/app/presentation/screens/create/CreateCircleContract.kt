package com.fundcircle.app.presentation.screens.create

import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.presentation.common.UiAction
import com.fundcircle.app.presentation.common.UiEffect
import com.fundcircle.app.presentation.common.UiState

data class CreateCircleUiState(
    val name: String = "",
    val currency: Currency = Currency.BDT,
    val description: String = "",
    val isLoading: Boolean = false,
    val isOffline: Boolean = false,
    val nameError: UiText? = null,
    val descriptionError: UiText? = null,
    val generalError: UiText? = null,
    val showCurrencySheet: Boolean = false
) : UiState {
    /** Errors show after Create circle is tapped (spec 6.13), so the button stays on until then. */
    val isCreateEnabled: Boolean get() = !isLoading
}

sealed interface CreateCircleUiAction : UiAction {
    data class NameChanged(val name: String) : CreateCircleUiAction
    data class CurrencySelected(val currency: Currency) : CreateCircleUiAction
    data class DescriptionChanged(val description: String) : CreateCircleUiAction
    data object CreateClicked : CreateCircleUiAction
    data object DismissError : CreateCircleUiAction
    data object OpenCurrencySheet : CreateCircleUiAction
    data object DismissCurrencySheet : CreateCircleUiAction
    data object BackClicked : CreateCircleUiAction
}

sealed interface CreateCircleUiEffect : UiEffect {
    data class NavigateToDashboard(val fundId: String) : CreateCircleUiEffect
    data object NavigateBack : CreateCircleUiEffect
}
