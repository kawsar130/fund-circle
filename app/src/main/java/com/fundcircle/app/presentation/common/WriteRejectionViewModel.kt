package com.fundcircle.app.presentation.common

import androidx.annotation.StringRes
import androidx.lifecycle.viewModelScope
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.common.WriteRejections
import com.fundcircle.app.domain.model.WriteKind
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Changes the server refused after the app said they were saved, shown one at a time. */
data class WriteRejectionUiState(val queue: List<UiText> = emptyList()) : UiState {
    val current: UiText? get() = queue.firstOrNull()
}

sealed interface WriteRejectionUiAction : UiAction {
    /** The person tapped OK on the notice showing now. */
    data object Dismiss : WriteRejectionUiAction
}

sealed interface WriteRejectionUiEffect : UiEffect

/**
 * Lives for the whole app, so a refusal is shown on whatever screen is open and survives
 * rotation: each notice stays in the queue until the person taps OK.
 */
@HiltViewModel
class WriteRejectionViewModel @Inject constructor(
    rejections: WriteRejections
) : BaseViewModel<WriteRejectionUiState, WriteRejectionUiAction, WriteRejectionUiEffect>(WriteRejectionUiState()) {

    init {
        viewModelScope.launch {
            rejections.rejected.collect { kind ->
                setState { copy(queue = queue + UiText.StringResource(noticeFor(kind))) }
            }
        }
    }

    override fun onAction(action: WriteRejectionUiAction) {
        when (action) {
            WriteRejectionUiAction.Dismiss -> setState { copy(queue = queue.drop(1)) }
        }
    }

    companion object {
        @StringRes
        fun noticeFor(kind: WriteKind): Int = when (kind) {
            WriteKind.DEPOSIT -> R.string.write_rejected_deposit
            WriteKind.EXPENSE -> R.string.write_rejected_expense
            WriteKind.REVERSAL -> R.string.write_rejected_reversal
            WriteKind.NEW_CIRCLE -> R.string.write_rejected_new_circle
            WriteKind.LOCK -> R.string.write_rejected_lock
            WriteKind.ADMIN_TRANSFER -> R.string.write_rejected_admin_transfer
            WriteKind.MY_DETAILS -> R.string.write_rejected_my_details
            WriteKind.NEW_MEMBER -> R.string.write_rejected_new_member
            WriteKind.MEMBER_STATUS -> R.string.write_rejected_member_status
            WriteKind.LEAVE -> R.string.write_rejected_leave
        }
    }
}
