package com.fundcircle.app.presentation.screens.profile

import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.presentation.common.UiAction
import com.fundcircle.app.presentation.common.UiEffect
import com.fundcircle.app.presentation.common.UiState

/** The editable values as they were loaded, to tell whether anything really changed. */
data class DetailsSnapshot(val nid: String, val nomineeName: String, val nomineePhone: String, val nomineeRelation: String)

/** Relationship choices, stored as the shown text, as before. */
val RelationshipChoices: List<Int> = listOf(
    R.string.relation_spouse, R.string.relation_child, R.string.relation_parent,
    R.string.relation_sibling, R.string.relation_partner, R.string.relation_other
)

/** My details (spec 6.11): name and phone to read, National ID and nominee to change. */
data class ProfileEditUiState(
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val fundId: String = "",
    val userId: String = "",
    val circle: FundCircle? = null,
    val name: String = "",
    val phone: String = "",
    val nidNumber: String = "",
    val nomineeName: String = "",
    val nomineePhone: String = "",
    val nomineeRelation: String = "",
    val loaded: DetailsSnapshot? = null,
    val showNidSheet: Boolean = false,
    val nidDraft: String = "",
    val showRelationSheet: Boolean = false,
    val nidError: UiText? = null,
    val nomineeNameError: UiText? = null,
    val nomineePhoneError: UiText? = null,
    val nomineeRelationError: UiText? = null,
    val generalError: UiText? = null,
    val loadError: UiText? = null
) : UiState {
    val hasChanges: Boolean
        get() = loaded != null && DetailsSnapshot(nidNumber.trim(), nomineeName.trim(), nomineePhone.trim(), nomineeRelation.trim()) != loaded

    val canSave: Boolean get() = hasChanges && !isSaving
}

sealed interface ProfileEditUiAction : UiAction {
    data class Init(val fundId: String) : ProfileEditUiAction
    data object OpenNidSheet : ProfileEditUiAction
    data class NidDraftChanged(val nid: String) : ProfileEditUiAction
    data object ConfirmNid : ProfileEditUiAction
    data object DismissNidSheet : ProfileEditUiAction
    data class NomineeNameChanged(val name: String) : ProfileEditUiAction
    data class NomineePhoneChanged(val phone: String) : ProfileEditUiAction
    data object OpenRelationSheet : ProfileEditUiAction
    data class SelectRelation(val relation: String) : ProfileEditUiAction
    data object DismissRelationSheet : ProfileEditUiAction
    data object Save : ProfileEditUiAction
    data object Retry : ProfileEditUiAction
    data object NavigateBack : ProfileEditUiAction
}

sealed interface ProfileEditUiEffect : UiEffect {
    data object NavigateBack : ProfileEditUiEffect
    data class ShowSnackbar(val message: UiText) : ProfileEditUiEffect
}
