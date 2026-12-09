package com.fundcircle.app.presentation.screens.members

import androidx.lifecycle.viewModelScope
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.usecase.AddMemberUseCase
import com.fundcircle.app.presentation.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class AddMemberViewModel @Inject constructor(
    private val addMemberUseCase: AddMemberUseCase
) : BaseViewModel<AddMemberUiState, AddMemberUiAction, AddMemberUiEffect>(AddMemberUiState()) {

    override fun onAction(action: AddMemberUiAction) {
        when (action) {
            // A sheet is not a route, so Members passes the circle in. Each opening of the sheet
            // starts empty; the view model outlives the sheet.
            is AddMemberUiAction.Open -> if (action.fundId.isNotBlank() && !uiState.value.isSubmitting) {
                setState { AddMemberUiState(fundId = action.fundId) }
            }
            // Editing a row clears that row's message; no new message appears before Add member.
            is AddMemberUiAction.NameChanged -> setState { copy(name = action.name, nameError = null) }
            is AddMemberUiAction.PhoneChanged -> setState { copy(phone = phoneInput(action.phone), phoneError = null) }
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
            copy(isSubmitting = false, emailError = UiText.StringResource(R.string.error_member_circle_limit))
        is FundCircleError.Validation.MemberNameRequired -> copy(isSubmitting = false, nameError = UiText.StringResource(R.string.add_member_error_name))
        is FundCircleError.Validation.InvalidPhone -> copy(isSubmitting = false, phoneError = UiText.StringResource(R.string.add_member_error_phone))
        is FundCircleError.Validation.InvalidEmail -> copy(isSubmitting = false, emailError = UiText.StringResource(R.string.add_member_error_email))
        is FundCircleError.Authorization -> copy(isSubmitting = false, generalError = UiText.StringResource(R.string.error_not_authorized))
        is FundCircleError.Business.CircleLocked -> copy(isSubmitting = false, generalError = UiText.StringResource(R.string.common_locked))
        is FundCircleError.Network -> copy(isSubmitting = false, generalError = UiText.StringResource(R.string.error_network_retry))
        else -> copy(isSubmitting = false, generalError = UiText.StringResource(R.string.error_save_failed))
    }

    companion object {
        private const val PHONE_DIGITS = 11

        /** What the phone field keeps of what is typed or pasted: its digits, 11 at most. The field applies it too. */
        fun phoneInput(raw: String): String = raw.filter { it.isDigit() }.take(PHONE_DIGITS)

        private val EMAIL = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    }
}
