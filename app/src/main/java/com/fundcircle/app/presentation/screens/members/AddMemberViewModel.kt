package com.fundcircle.app.presentation.screens.members

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.usecase.AddMemberUseCase
import com.fundcircle.app.presentation.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AddMemberViewModel @Inject constructor(
    private val addMemberUseCase: AddMemberUseCase,
    savedStateHandle: SavedStateHandle
) : BaseViewModel<AddMemberUiState, AddMemberUiAction, AddMemberUiEffect>(AddMemberUiState()) {

    init {
        savedStateHandle.get<String>(KEY_FUND_ID)?.takeIf { it.isNotBlank() }?.let { fundId ->
            setState { copy(fundId = fundId) }
        }
    }

    override fun onAction(action: AddMemberUiAction) {
        when (action) {
            // Each opening of the sheet starts empty; the view model outlives the sheet.
            is AddMemberUiAction.Init -> if (action.fundId.isNotBlank() && !uiState.value.isSubmitting) {
                setState { AddMemberUiState(fundId = action.fundId) }
            }
            // Editing a row clears that row's message; no new message appears before Add member.
            is AddMemberUiAction.NameChanged -> setState { copy(name = action.name, nameError = null) }
            is AddMemberUiAction.PhoneChanged -> setState { copy(phone = action.phone.filter { it.isDigit() }.take(PHONE_DIGITS), phoneError = null) }
            is AddMemberUiAction.EmailChanged -> setState { copy(email = action.email, emailError = null) }
            AddMemberUiAction.Submit -> submit()
        }
    }

    private fun submit() {
        val current = uiState.value
        if (current.isSubmitting) return
        val name = current.name.trim()
        val phone = current.phone.trim()
        val email = current.email.trim()

        val nameError = UiText.StringResource(R.string.add_member_error_name).takeIf { name.length !in 2..100 }
        val phoneError = UiText.StringResource(R.string.add_member_error_phone).takeIf { phone.length != PHONE_DIGITS }
        val emailError = UiText.StringResource(R.string.add_member_error_email).takeIf { !EMAIL.matches(email) }
        if (nameError != null || phoneError != null || emailError != null) {
            setState { copy(nameError = nameError, phoneError = phoneError, emailError = emailError) }
            return
        }

        // Marked synchronously so a second tap is refused before the coroutine runs.
        setState { copy(isSubmitting = true, generalError = null) }
        viewModelScope.launch {
            addMemberUseCase(fundId = current.fundId, name = name, phone = phone, email = email).fold(
                onSuccess = {
                    setState { AddMemberUiState(fundId = fundId) }
                    sendEffect(AddMemberUiEffect.MemberAdded(UiText.StringResource(R.string.add_member_done, name)))
                },
                onFailure = { error -> setState { failed(error) } }
            )
        }
    }

    private fun AddMemberUiState.failed(error: Throwable): AddMemberUiState = when (error) {
        is FundCircleError.Conflict.DuplicateEntry -> copy(isSubmitting = false, emailError = UiText.StringResource(R.string.add_member_error_duplicate))
        is FundCircleError.Business.MemberCircleLimitReached ->
            copy(isSubmitting = false, emailError = UiText.StringResource(R.string.add_member_error_circle_limit))
        is FundCircleError.Validation.MemberNameRequired -> copy(isSubmitting = false, nameError = UiText.StringResource(R.string.add_member_error_name))
        is FundCircleError.Validation.InvalidPhone -> copy(isSubmitting = false, phoneError = UiText.StringResource(R.string.add_member_error_phone))
        is FundCircleError.Validation.InvalidEmail -> copy(isSubmitting = false, emailError = UiText.StringResource(R.string.add_member_error_email))
        is FundCircleError.Authorization -> copy(isSubmitting = false, generalError = UiText.StringResource(R.string.error_not_authorized))
        is FundCircleError.Business.CircleLocked -> copy(isSubmitting = false, generalError = UiText.StringResource(R.string.home_locked))
        is FundCircleError.Network -> copy(isSubmitting = false, generalError = UiText.StringResource(R.string.error_network_retry))
        else -> copy(isSubmitting = false, generalError = UiText.StringResource(R.string.new_entry_error_save))
    }

    companion object {
        const val KEY_FUND_ID = "fundId"
        private const val PHONE_DIGITS = 11
        private val EMAIL = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
