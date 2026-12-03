package com.fundcircle.app.presentation.screens.members.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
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
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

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
        val fundId: String? = savedStateHandle[KEY_FUND_ID]
        val userId: String? = savedStateHandle[KEY_USER_ID] ?: savedStateHandle[KEY_MEMBER_ID]
        if (!fundId.isNullOrBlank() && !userId.isNullOrBlank()) {
            loadMember(fundId, userId)
        }
        observeNetwork()
    }

    override fun onAction(action: MemberDetailUiAction) {
        when (action) {
            is MemberDetailUiAction.Init -> {
                val current = uiState.value
                if (action.fundId != current.fundId || action.userId != current.userId) loadMember(action.fundId, action.userId)
            }
            is MemberDetailUiAction.ClickDeposit -> sendEffect(
                MemberDetailUiEffect.NavigateToTransactionDetail(uiState.value.fundId, action.txId, isExpense = false)
            )
            MemberDetailUiAction.ToggleRevealNid -> setState { copy(isNidRevealed = !isNidRevealed).withPage() }
            MemberDetailUiAction.RetryDetails -> uiState.value.member?.let { loadKyc(uiState.value.fundId, it.userId, retry = true) }
            MemberDetailUiAction.NavigateToProfileEdit -> sendEffect(MemberDetailUiEffect.NavigateToProfileEdit(uiState.value.fundId))
            is MemberDetailUiAction.RequestStatusChange -> setState { copy(pendingAction = action.action) }
            MemberDetailUiAction.DismissStatusChangeDialog -> if (!uiState.value.isUpdatingStatus) setState { copy(pendingAction = null) }
            MemberDetailUiAction.ConfirmStatusChange -> confirmStatusChange()
            MemberDetailUiAction.Refresh -> uiState.value.let { loadMember(it.fundId, it.userId) }
            MemberDetailUiAction.NavigateBack -> sendEffect(MemberDetailUiEffect.NavigateBack)
        }
    }

    private fun loadMember(fundId: String, userId: String) {
        if (fundId.isBlank() || userId.isBlank()) return
        // Another member's details must never show while this one's load.
        val sameMember = userId == uiState.value.userId
        setState {
            val fresh = copy(fundId = fundId, userId = userId, isLoading = true, loadError = null, memberMissing = false)
            if (sameMember) fresh else fresh.copy(kyc = null, kycFailed = false, kycLoading = false, isNidRevealed = false).withPage()
        }
        kycLoadedFor = null
        dataCollectionJob?.cancel()
        depositsJob?.cancel()
        kycJob?.cancel()
        dataCollectionJob = viewModelScope.launch {
            combine(
                observeCircleUseCase(fundId),
                observeMemberUseCase(fundId, userId),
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
                        (member.userId == currentUid || member.email.equals(currentEmail, ignoreCase = true))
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
                        loadDeposits(fundId, member.userId, member.email)
                        // Only the admin looking at someone else sees the Details panel, so only then is the
                        // National ID read; on their own page the admin uses My details.
                        if (isAdmin && !isSelf) loadKyc(fundId, member.userId)
                    }
                }
        }
    }

    /** [retry] is Try again: it loads even if loaded before, and the row says so while it runs. */
    private fun loadKyc(fundId: String, memberUserId: String, retry: Boolean = false) {
        if (kycJob?.isActive == true) return
        if (!retry && kycLoadedFor == memberUserId) return
        // Loading again after a failure, by Try again or on its own, says so on the row.
        if (retry || uiState.value.kycFailed) setState { copy(kycLoading = true) }
        kycJob = viewModelScope.launch {
            getMemberKycUseCase(fundId, memberUserId).fold(
                onSuccess = { kyc ->
                    kycLoadedFor = memberUserId
                    setState { copy(kyc = kyc, kycFailed = false, kycLoading = false).withPage() }
                },
                onFailure = { error ->
                    // No details document just means none given yet; anything else is a failed load,
                    // which the panel says instead of reading "Not provided yet".
                    val nothingGiven = error is FundCircleError.NotFound
                    if (nothingGiven) kycLoadedFor = memberUserId
                    setState { copy(kyc = null, kycFailed = !nothingGiven, kycLoading = false).withPage() }
                }
            )
        }
    }

    private fun loadDeposits(fundId: String, memberUserId: String, memberEmail: String?) {
        if (depositsJob?.isActive == true) return
        depositsJob = viewModelScope.launch {
            getMemberDepositsUseCase(fundId, memberUserId, memberEmail)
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
        if (state.userId == state.circle?.adminId) {
            setState { copy(pendingAction = null) }
            return
        }
        if (state.circle?.isLocked == true) {
            setState { copy(pendingAction = null) }
            sendEffect(MemberDetailUiEffect.ShowSnackbar(UiText.StringResource(R.string.home_locked)))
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
            toggleMemberStatusUseCase(state.fundId, state.userId, member.email, member.status, action.target).fold(
                onSuccess = {
                    setState { copy(isUpdatingStatus = false, pendingAction = null) }
                    sendEffect(MemberDetailUiEffect.ShowSnackbar(UiText.StringResource(doneMessage(action))))
                },
                onFailure = { error ->
                    setState { copy(isUpdatingStatus = false, pendingAction = null) }
                    val message = when (error) {
                        is FundCircleError.Business.CircleLocked -> R.string.home_locked
                        FundCircleError.Business.MemberCircleLimitReached -> R.string.add_member_error_circle_limit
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

    private fun observeNetwork() {
        viewModelScope.launch {
            networkMonitor.isOnline.collect { isOnline -> setState { copy(isOffline = !isOnline) } }
        }
    }

    companion object {
        const val KEY_FUND_ID = "fundId"
        const val KEY_USER_ID = "userId"
        const val KEY_MEMBER_ID = "memberId"
    }
}
