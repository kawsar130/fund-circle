package com.fundcircle.app.presentation.screens.home

import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.presentation.common.UiAction
import com.fundcircle.app.presentation.common.UiEffect
import com.fundcircle.app.presentation.common.UiState

/**
 * MVI contract for Home (spec 6.3): the balance, the members line, entries new since the last
 * visit, and the rest of the recent entries.
 */
data class HomeUiState(
    val isLoading: Boolean = true,
    val circle: FundCircle? = null,
    val entries: HomeEntries = HomeEntries(),
    /** When this member last left Home on this device, read once when Home opens; null on a first visit. */
    val lastVisit: Long? = null,
    val membersLine: MembersLineContent? = null,
    val selfEmail: String? = null,
    val isOffline: Boolean = false,
    val isAdmin: Boolean = false,
    /** The time Home loaded, for relative dates and the "Since …" label. */
    val now: Long = 0L,
    val errorMessage: UiText? = null
) : UiState {
    /** Only the admin adds entries, and not to a locked circle. */
    val canAddEntries: Boolean get() = isAdmin && circle?.isLocked == false
    val hasNoEntries: Boolean get() = entries.sinceLastVisit.isEmpty() && entries.earlier.isEmpty()
    /** The floating "Add entry" hides while the empty state offers "Add the first entry". */
    val showsFloatingAddEntry: Boolean get() = canAddEntries && !hasNoEntries && circle != null
}

sealed interface HomeUiAction : UiAction {
    data object Refresh : HomeUiAction
    /** Home stopped being visible: store this visit. */
    data object LeftHome : HomeUiAction
    /** Home is visible again: refresh "today" for dates and the Since label. */
    data object ReturnedToHome : HomeUiAction
    data class OpenEntry(val txId: String, val isExpense: Boolean) : HomeUiAction
    data object AddEntry : HomeUiAction
    data object OpenAllActivity : HomeUiAction
    data object OpenMembers : HomeUiAction
    data object OpenSettings : HomeUiAction
    data object GoBack : HomeUiAction
    data object DismissError : HomeUiAction
}

sealed interface HomeUiEffect : UiEffect {
    data class NavigateToActivity(val fundId: String) : HomeUiEffect
    data class NavigateToEntry(val fundId: String, val txId: String, val isExpense: Boolean) : HomeUiEffect
    data class OpenAddEntry(val fundId: String) : HomeUiEffect
    data class NavigateToMembers(val fundId: String) : HomeUiEffect
    data class NavigateToSettings(val fundId: String) : HomeUiEffect
    data object NavigateBack : HomeUiEffect
}
