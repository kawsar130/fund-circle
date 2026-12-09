package com.fundcircle.app.presentation.screens.home

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fundcircle.app.R
import com.fundcircle.app.core.common.Clock
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.repository.LastVisitRepository
import com.fundcircle.app.domain.usecase.ForgetActiveCircleUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleMembersUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleUseCase
import com.fundcircle.app.domain.usecase.ObserveEntriesChangedSinceUseCase
import com.fundcircle.app.domain.usecase.ObserveRecentTransactionsUseCase
import com.fundcircle.app.domain.usecase.SetActiveCircleUseCase
import com.fundcircle.app.presentation.common.BaseViewModel
import com.fundcircle.app.presentation.common.toUiText
import com.fundcircle.app.presentation.navigation.ScreenRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Home (spec 6.3). The balance and totals come from the circle document only (Invariant 2); the
 * entry lists are for display. The last visit is read once, when Home first knows who is signed
 * in, so the same entries stay marked new for as long as this Home is open.
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val observeCircleUseCase: ObserveCircleUseCase,
    private val observeRecentTransactionsUseCase: ObserveRecentTransactionsUseCase,
    private val observeEntriesChangedSinceUseCase: ObserveEntriesChangedSinceUseCase,
    private val observeCircleMembersUseCase: ObserveCircleMembersUseCase,
    private val lastVisitRepository: LastVisitRepository,
    private val networkMonitor: NetworkMonitor,
    private val authRepository: AuthRepository,
    private val setActiveCircleUseCase: SetActiveCircleUseCase,
    private val forgetActiveCircleUseCase: ForgetActiveCircleUseCase,
    private val clock: Clock
) : BaseViewModel<HomeUiState, HomeUiAction, HomeUiEffect>(HomeUiState()) {

    val fundId: String = savedStateHandle.toRoute<ScreenRoute.Circle>().fundId

    private var homeJob: Job? = null

    /** Marks this circle as the one to reopen at launch; a later forget must run after it. */
    private var rememberJob: Job? = null

    /** Last visits read so far, per signed-in user; a stored null means "no visit before". */
    private val lastVisits = mutableMapOf<String, Long?>()
    private var signedInUserId: String? = null

    init {
        observeConnectivity(networkMonitor) { offline -> copy(isOffline = offline) }
        if (fundId.isNotBlank()) {
            rememberJob = viewModelScope.launch { setActiveCircleUseCase(fundId) }
        }
        observeHome()
    }

    private fun lastVisitFor(userId: String): Long? =
        lastVisits.getOrPut(userId) { lastVisitRepository.lastVisit(fundId, userId) }

    private data class Session(val userId: String, val email: String?, val lastVisit: Long?)

    private data class HomeData(
        val circle: FundCircle,
        val session: Session,
        val entries: HomeEntries,
        val membersLine: MembersLineContent
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeHome() {
        if (fundId.isBlank()) {
            setState { copy(isLoading = false, errorMessage = UiText.StringResource(R.string.error_circle_not_found)) }
            return
        }

        homeJob?.cancel()
        homeJob = viewModelScope.launch {
            setState { copy(isLoading = true, errorMessage = null, now = clock.now()) }

            // Only who is signed in matters here. A refreshed token, or Home marking this circle as the
            // active one, changes the session object but must not restart the entry listeners.
            val sessions: Flow<Session> = authRepository.userSession
                .filterNotNull()
                .map { user -> user.uid to user.email }
                .distinctUntilChanged()
                .map { (uid, email) -> Session(uid, email, lastVisitFor(uid)) }

            val sessionAndEntries = sessions.flatMapLatest { session ->
                val changed = session.lastVisit?.let {
                    observeEntriesChangedSinceUseCase(fundId, it, HomeEntriesBuilder.MAX_NEW + 1)
                } ?: flowOf(emptyList())
                combine(observeRecentTransactionsUseCase(fundId, RECENT_TX_LIMIT), changed) { recent, changedEntries ->
                    session to HomeEntriesBuilder.build(recent, changedEntries, session.lastVisit)
                }
            }

            combine(
                observeCircleUseCase(fundId),
                sessionAndEntries,
                observeCircleMembersUseCase(fundId)
            ) { circle, (session, entries), members ->
                HomeData(circle, session, entries, MembersLine.build(members, session.email, circle.memberCount))
            }.catch { error ->
                setState { copy(isLoading = false, errorMessage = error.toLoadErrorText()) }
                if (error.meansNoLongerInCircle()) forgetThisCircle()
            }.collectLatest { data ->
                signedInUserId = data.session.userId
                val email = data.session.email.orEmpty()
                val isAdmin = data.circle.adminId == data.session.userId ||
                    (email.isNotBlank() && data.circle.adminEmail.equals(email, ignoreCase = true))
                setState {
                    copy(
                        isLoading = false,
                        circle = data.circle,
                        entries = data.entries,
                        lastVisit = data.session.lastVisit,
                        membersLine = data.membersLine,
                        selfEmail = data.session.email,
                        isAdmin = isAdmin,
                        errorMessage = null
                    )
                }
            }
        }
    }

    /**
     * The person left on another phone, the admin removed them, or the circle is gone: the rules refuse
     * the read. Launch must stop reopening it, or every start lands on this error.
     */
    private fun Throwable.meansNoLongerInCircle(): Boolean =
        this is FundCircleError.Authorization.NotAuthorized ||
            this is FundCircleError.Authorization.NotCircleMember ||
            this is FundCircleError.NotFound

    private fun forgetThisCircle() {
        viewModelScope.launch {
            rememberJob?.join()
            forgetActiveCircleUseCase(fundId)
        }
    }

    private fun Throwable.toLoadErrorText(): UiText = when (this) {
        is FundCircleError.Network -> UiText.StringResource(R.string.home_error_loading)
        else -> toUiText(fallback = R.string.home_error_loading)
    }

    override fun onAction(action: HomeUiAction) {
        when (action) {
            HomeUiAction.Refresh -> observeHome()
            HomeUiAction.LeftHome -> signedInUserId?.let { lastVisitRepository.markVisited(fundId, it, clock.now()) }
            is HomeUiAction.OpenEntry -> sendEffect(HomeUiEffect.NavigateToEntry(action.txId, action.isExpense))
            HomeUiAction.AddEntry -> if (uiState.value.canAddEntries) sendEffect(HomeUiEffect.OpenAddEntry(fundId))
            HomeUiAction.OpenAllActivity -> sendEffect(HomeUiEffect.NavigateToActivity)
            HomeUiAction.OpenMembers -> sendEffect(HomeUiEffect.NavigateToMembers)
            HomeUiAction.OpenSettings -> sendEffect(HomeUiEffect.NavigateToSettings)
            HomeUiAction.GoBack -> sendEffect(HomeUiEffect.NavigateBack)
            HomeUiAction.DismissError -> setState { copy(errorMessage = null) }
            HomeUiAction.ReturnedToHome -> setState { copy(now = clock.now()) }
        }
    }

    companion object {
        const val RECENT_TX_LIMIT = 5
    }
}
