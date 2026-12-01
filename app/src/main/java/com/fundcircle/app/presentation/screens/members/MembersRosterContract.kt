package com.fundcircle.app.presentation.screens.members

import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.presentation.common.UiAction
import com.fundcircle.app.presentation.common.UiEffect
import com.fundcircle.app.presentation.common.UiState

/**
 * Members (spec 6.8): who is in the circle and what each has paid in.
 */
data class MembersRosterUiState(
    val isLoading: Boolean = true,
    val fundId: String = "",
    val circle: FundCircle? = null,
    val members: List<CircleMember> = emptyList(),
    val content: MembersContent = MembersContent(),
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val selfUid: String? = null,
    val selfEmail: String? = null,
    val isAdmin: Boolean = false,
    val isLocked: Boolean = false,
    val isOffline: Boolean = false,
    val showAddMemberSheet: Boolean = false,
    val loadError: UiText? = null,
) : UiState {
    /** The floating Add member button shows for the admin once the list has loaded. */
    val showsAddMember: Boolean get() = canAddMembers && loadError == null && !isLoading

    /** Search appears once the list is long enough to need it (spec 6.8). */
    val showSearch: Boolean get() = members.size > SEARCH_FROM

    val canAddMembers: Boolean get() = isAdmin && !isLocked

    companion object {
        const val SEARCH_FROM = 8
    }
}

sealed interface MembersRosterUiAction : UiAction {
    data class Init(val fundId: String) : MembersRosterUiAction
    data class SearchQueryChanged(val query: String) : MembersRosterUiAction
    data class SetSearchActive(val active: Boolean) : MembersRosterUiAction
    data class ClickMember(val userId: String) : MembersRosterUiAction
    data object OpenAddMemberSheet : MembersRosterUiAction
    data object DismissAddMemberSheet : MembersRosterUiAction
    data object Refresh : MembersRosterUiAction
    data object NavigateBack : MembersRosterUiAction
}

sealed interface MembersRosterUiEffect : UiEffect {
    data class NavigateToMemberDetail(val fundId: String, val userId: String) : MembersRosterUiEffect
    data object NavigateBack : MembersRosterUiEffect
}
