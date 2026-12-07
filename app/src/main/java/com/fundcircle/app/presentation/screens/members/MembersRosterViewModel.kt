package com.fundcircle.app.presentation.screens.members

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.usecase.ObserveCircleMembersUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleUseCase
import com.fundcircle.app.presentation.common.BaseViewModel
import com.fundcircle.app.presentation.navigation.ScreenRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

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
        loadMembers(savedStateHandle.toRoute<ScreenRoute.MembersRoster>().fundId)
        observeConnectivity(networkMonitor) { offline -> copy(isOffline = offline) }
    }

    override fun onAction(action: MembersRosterUiAction) {
        when (action) {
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
                        memberDocId = action.memberDocId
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
            is MembersRosterUiAction.NavigateBack -> {
                sendEffect(MembersRosterUiEffect.NavigateBack)
            }
        }
    }

    private fun loadMembers(fundId: String) {
        if (fundId.isBlank()) return
        setState { copy(fundId = fundId, isLoading = true, loadError = null) }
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
                        members.any { it.memberDocId == currentUid && it.role == MemberRole.ADMIN }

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

}
