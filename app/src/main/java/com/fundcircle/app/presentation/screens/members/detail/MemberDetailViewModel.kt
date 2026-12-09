package com.fundcircle.app.presentation.screens.members.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fundcircle.app.R
import com.fundcircle.app.core.common.Clock
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.usecase.GetMemberDepositsUseCase
import com.fundcircle.app.domain.usecase.GetMemberKycUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleUseCase
import com.fundcircle.app.domain.usecase.ObserveMemberUseCase
import com.fundcircle.app.domain.usecase.ToggleMemberStatusUseCase
import com.fundcircle.app.presentation.common.BaseViewModel
import com.fundcircle.app.presentation.navigation.ScreenRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

@HiltViewModel
class MemberDetailViewModel @Inject constructor(
    private val observeMemberUseCase: ObserveMemberUseCase,
    private val observeCircleUseCase: ObserveCircleUseCase,
    private val getMemberDepositsUseCase: GetMemberDepositsUseCase,
    private val getMemberKycUseCase: GetMemberKycUseCase,
    private val toggleMemberStatusUseCase: ToggleMemberStatusUseCase,
    private val authRepository: AuthRepository,
    private val networkMonitor: NetworkMonitor,
    private val clock: Clock,
    savedStateHandle: SavedStateHandle
) : BaseViewModel<MemberDetailUiState, MemberDetailUiAction, MemberDetailUiEffect>(MemberDetailUiState()) {

    private var dataCollectionJob: Job? = null
    private var depositsJob: Job? = null
    private var kycJob: Job? = null
    /** The member whose details are loaded, so an update to the same member doesn't fetch them again. */
    private var kycLoadedFor: String? = null

    init {
        val circle = savedStateHandle.toRoute<ScreenRoute.Circle>()
        val route = savedStateHandle.toRoute<ScreenRoute.MemberDetail>()
        loadMember(circle.fundId, route.memberDocId)
        observeConnectivity(networkMonitor) { offline -> copy(isOffline = offline) }
    }

    override fun onAction(action: MemberDetailUiAction) {
        when (action) {
            is MemberDetailUiAction.ClickDeposit -> sendEffect(
                MemberDetailUiEffect.NavigateToEntry(action.txId, isExpense = false)
            )
            MemberDetailUiAction.ToggleRevealNid -> setState { copy(isNidRevealed = !isNidRevealed).withPage() }
            MemberDetailUiAction.RetryDetails -> uiState.value.member?.let { loadKyc(uiState.value.fundId, it.memberDocId, retry = true) }
            MemberDetailUiAction.NavigateToMyDetails -> sendEffect(MemberDetailUiEffect.NavigateToMyDetails)
            is MemberDetailUiAction.RequestStatusChange -> setState { copy(pendingAction = action.action) }
            MemberDetailUiAction.DismissStatusChangeDialog -> if (!uiState.value.isUpdatingStatus) setState { copy(pendingAction = null) }
            MemberDetailUiAction.ConfirmStatusChange -> confirmStatusChange()
            MemberDetailUiAction.Refresh -> uiState.value.let { loadMember(it.fundId, it.memberDocId) }
            MemberDetailUiAction.NavigateBack -> sendEffect(MemberDetailUiEffect.NavigateBack)
        }
    }

    private fun loadMember(fundId: String, memberDocId: String) {
        if (fundId.isBlank() || memberDocId.isBlank()) return
        // Another member's details must never show while this one's load.
        val sameMember = memberDocId == uiState.value.memberDocId
        setState {
            val fresh = copy(fundId = fundId, memberDocId = memberDocId, isLoading = true, loadError = null, memberMissing = false)
            if (sameMember) fresh else fresh.copy(kyc = null, kycFailed = false, kycLoading = false, isNidRevealed = false).withPage()
        }
        kycLoadedFor = null
        dataCollectionJob?.cancel()
        depositsJob?.cancel()
        kycJob?.cancel()
        dataCollectionJob = viewModelScope.launch {
            combine(
                observeCircleUseCase(fundId),
                observeMemberUseCase(fundId, memberDocId),
                authRepository.userSession
            ) { circle, member, session -> Triple(circle, member, session) }
                .catch {
                    setState { copy(isLoading = false, memberMissing = false, loadError = UiText.StringResource(R.string.member_error_loading)) }
                }
                .collect { (circle, member, session) ->
                    val currentUid = session?.uid.orEmpty()
                    val currentEmail = session?.email.orEmpty()
                    val isAdmin = circle.adminId == currentUid || circle.adminEmail.equals(currentEmail, ignoreCase = true)
                    val isSelf = member != null &&
                        (member.memberDocId == currentUid || member.email.equals(currentEmail, ignoreCase = true))
                    setState {
                        copy(
                            isLoading = false,
                            circle = circle,
                            member = member,
                            isAdmin = isAdmin,
                            isSelf = isSelf,
                            selfEmail = session?.email,
                            now = clock.now(),
                            loadError = if (member == null) UiText.StringResource(R.string.member_error_not_found) else null,
                            memberMissing = member == null
                        ).withPage()
                    }
                    if (member != null) {
                        loadDeposits(fundId, member.memberDocId, member.email)
                        // Only the admin looking at someone else sees the Details panel, so only then is the
                        // National ID read; on their own page the admin uses My details.
                        if (isAdmin && !isSelf) loadKyc(fundId, member.memberDocId)
                    }
                }
        }
    }

    /** [retry] is Try again: it loads even if loaded before, and the row says so while it runs. */
    private fun loadKyc(fundId: String, memberDocId: String, retry: Boolean = false) {
        if (kycJob?.isActive == true) return
        if (!retry && kycLoadedFor == memberDocId) return
        // Loading again after a failure, by Try again or on its own, says so on the row.
        if (retry || uiState.value.kycFailed) setState { copy(kycLoading = true) }
        kycJob = viewModelScope.launch {
            getMemberKycUseCase(fundId, memberDocId).fold(
                onSuccess = { kyc ->
                    kycLoadedFor = memberDocId
                    setState { copy(kyc = kyc, kycFailed = false, kycLoading = false).withPage() }
                },
                onFailure = { error ->
                    // No details document just means none given yet; anything else is a failed load,
                    // which the panel says instead of reading "Not provided yet".
                    val nothingGiven = error is FundCircleError.NotFound
                    if (nothingGiven) kycLoadedFor = memberDocId
                    setState { copy(kyc = null, kycFailed = !nothingGiven, kycLoading = false).withPage() }
                }
            )
        }
    }

    private fun loadDeposits(fundId: String, memberDocId: String, memberEmail: String?) {
        if (depositsJob?.isActive == true) return
        depositsJob = viewModelScope.launch {
            getMemberDepositsUseCase(fundId, memberDocId, memberEmail)
                .catch { /* The list stays empty; the totals still come from the member document. */ }
                .collect { deposits -> setState { copy(deposits = deposits, now = clock.now()).withPage() } }
        }
    }

    private fun MemberDetailUiState.withPage(): MemberDetailUiState {
        val member = member ?: return copy(page = null)
        val circle = circle ?: return copy(page = null)
        return copy(
            page = MemberPage.build(
                member, circle, deposits, kyc, isNidRevealed, isAdmin, isSelf, selfEmail, now,
                TimeZone.getDefault(), Locale.getDefault(), kycFailed
            )
        )
    }

    private fun confirmStatusChange() {
        val state = uiState.value
        val action = state.pendingAction ?: return
        if (state.isUpdatingStatus) return
        // The page never offers these, but a stale dialog must not change the circle's admin or a locked circle.
        if (state.memberDocId == state.circle?.adminId) {
            setState { copy(pendingAction = null) }
            return
        }
        if (state.circle?.isLocked == true) {
            setState { copy(pendingAction = null) }
            sendEffect(MemberDetailUiEffect.ShowSnackbar(UiText.StringResource(R.string.common_locked)))
            return
        }

        // The count change depends on where the member is coming from; with no member loaded,
        // the page offers no actions.
        val member = state.member ?: run {
            setState { copy(pendingAction = null) }
            return
        }

        setState { copy(isUpdatingStatus = true) }
        viewModelScope.launch {
            toggleMemberStatusUseCase(state.fundId, state.memberDocId, member.email, member.status, action.target).fold(
                onSuccess = {
                    setState { copy(isUpdatingStatus = false, pendingAction = null) }
                    sendEffect(MemberDetailUiEffect.ShowSnackbar(UiText.StringResource(doneMessage(action))))
                },
                onFailure = { error ->
                    setState { copy(isUpdatingStatus = false, pendingAction = null) }
                    val message = when (error) {
                        is FundCircleError.Business.CircleLocked -> R.string.common_locked
                        FundCircleError.Business.MemberCircleLimitReached -> R.string.error_member_circle_limit
                        else -> R.string.member_error_update
                    }
                    sendEffect(MemberDetailUiEffect.ShowSnackbar(UiText.StringResource(message)))
                }
            )
        }
    }

    private fun doneMessage(action: MemberAction): Int = when (action) {
        MemberAction.DEACTIVATE -> R.string.member_done_deactivated
        MemberAction.MARK_LEFT -> R.string.member_done_left
        MemberAction.REACTIVATE -> R.string.member_done_reactivated
    }

}
