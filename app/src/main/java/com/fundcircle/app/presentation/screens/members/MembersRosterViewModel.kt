package com.fundcircle.app.presentation.screens.members

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.usecase.ObserveCircleMembersUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleUseCase
import com.fundcircle.app.presentation.common.BaseViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MembersRosterViewModel @Inject constructor(
    private val observeCircleMembersUseCase: ObserveCircleMembersUseCase,
    private val observeCircleUseCase: ObserveCircleUseCase,
    private val authRepository: AuthRepository,
    private val networkMonitor: NetworkMonitor,
    savedStateHandle: SavedStateHandle
) : BaseViewModel<MembersRosterUiState, MembersRosterUiAction, MembersRosterUiEffect>(
    MembersRosterUiState()
) {
    private var dataCollectionJob: Job? = null

    init {
        val fundId: String? = savedStateHandle[KEY_FUND_ID]
        if (!fundId.isNullOrBlank()) {
            loadMembers(fundId)
        }
        observeNetwork()
    }

    override fun onAction(action: MembersRosterUiAction) {
        when (action) {
            // Init comes again each time Members returns to the screen; the live listener is
            // already running, so reloading would only blank the list and lose the scroll place.
            is MembersRosterUiAction.Init -> if (action.fundId != uiState.value.fundId || dataCollectionJob == null) {
                loadMembers(action.fundId)
            }
            is MembersRosterUiAction.SearchQueryChanged -> {
                setState { copy(searchQuery = action.query).withContent() }
            }
            is MembersRosterUiAction.SetSearchActive -> {
                // Closing search clears it, so the whole list comes back.
                setState { copy(isSearchActive = action.active, searchQuery = if (action.active) searchQuery else "").withContent() }
            }
            is MembersRosterUiAction.ClickMember -> {
                sendEffect(
                    MembersRosterUiEffect.NavigateToMemberDetail(
                        fundId = uiState.value.fundId,
                        userId = action.userId
                    )
                )
            }
            is MembersRosterUiAction.OpenAddMemberSheet -> {
                setState { copy(showAddMemberSheet = true) }
            }
            is MembersRosterUiAction.DismissAddMemberSheet -> {
                setState { copy(showAddMemberSheet = false) }
            }
            is MembersRosterUiAction.Refresh -> {
                loadMembers(uiState.value.fundId)
            }
            is MembersRosterUiAction.DismissError -> {
                setState { copy(errorMessage = null) }
            }
            is MembersRosterUiAction.NavigateBack -> {
                sendEffect(MembersRosterUiEffect.NavigateBack)
            }
        }
    }

    private fun loadMembers(fundId: String) {
        if (fundId.isBlank()) return
        setState { copy(fundId = fundId, isLoading = true, loadError = null, errorMessage = null) }
        dataCollectionJob?.cancel()

        dataCollectionJob = viewModelScope.launch {
            combine(
                observeCircleUseCase(fundId),
                observeCircleMembersUseCase(fundId),
                authRepository.userSession
            ) { circle, members, session ->
                val currentUid = session?.uid.orEmpty()
                val currentEmail = session?.email.orEmpty()
                val isAdmin = circle.adminId == currentUid ||
                        circle.adminEmail.equals(currentEmail, ignoreCase = true) ||
                        members.any { it.userId == currentUid && it.role == MemberRole.ADMIN }

                // Totals come from each member document (Invariant 2), not from scanning deposits.
                setState {
                    copy(
                        isLoading = false,
                        circle = circle,
                        members = members,
                        isAdmin = isAdmin,
                        isLocked = circle.isLocked,
                        selfUid = session?.uid,
                        selfEmail = session?.email,
                        loadError = null
                    ).withContent()
                }
            }.catch {
                setState {
                    copy(
                        isLoading = false,
                        loadError = UiText.StringResource(R.string.members_error_loading)
                    )
                }
            }.collect { }
        }
    }

    private fun MembersRosterUiState.withContent(): MembersRosterUiState = copy(
        content = MembersList.build(members, selfUid, selfEmail, circle?.adminId.orEmpty(), searchQuery)
    )

    private fun observeNetwork() {
        viewModelScope.launch {
            networkMonitor.isOnline.collect { isOnline ->
                setState { copy(isOffline = !isOnline) }
            }
        }
    }

    companion object {
        const val KEY_FUND_ID = "fundId"
    }
}
