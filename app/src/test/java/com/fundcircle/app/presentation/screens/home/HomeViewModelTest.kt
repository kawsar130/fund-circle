package com.fundcircle.app.presentation.screens.home

import app.cash.turbine.test
import com.fundcircle.app.R
import com.fundcircle.app.core.common.Clock
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.model.UserSession
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.repository.LastVisitRepository
import com.fundcircle.app.domain.usecase.ObserveCircleMembersUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleUseCase
import com.fundcircle.app.domain.usecase.ObserveEntriesChangedSinceUseCase
import com.fundcircle.app.domain.usecase.ObserveRecentTransactionsUseCase
import com.fundcircle.app.domain.usecase.ForgetActiveCircleUseCase
import com.fundcircle.app.domain.usecase.SetActiveCircleUseCase
import com.fundcircle.app.testutil.FakeNetworkMonitor
import com.fundcircle.app.testutil.aCircle
import com.fundcircle.app.testutil.aMember
import com.fundcircle.app.testutil.aSession
import com.fundcircle.app.testutil.aTransactionItem
import com.fundcircle.app.testutil.circleHandle
import com.google.common.truth.Truth.assertThat
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
/** Robolectric: the ViewModel reads its route with toRoute, which needs a real Bundle. */
@RunWith(RobolectricTestRunner::class)
class HomeViewModelTest {

    private val observeCircleUseCase: ObserveCircleUseCase = mockk(relaxed = true)
    private val observeRecentTransactionsUseCase: ObserveRecentTransactionsUseCase = mockk(relaxed = true)
    private val observeEntriesChangedSinceUseCase: ObserveEntriesChangedSinceUseCase = mockk(relaxed = true)
    private val observeCircleMembersUseCase: ObserveCircleMembersUseCase = mockk(relaxed = true)
    private val lastVisitRepository: LastVisitRepository = mockk(relaxed = true)
    private val networkMonitor = FakeNetworkMonitor()
    private val authRepository: AuthRepository = mockk(relaxed = true)
    private val clock = Clock { NOW }

    private val testDispatcher = StandardTestDispatcher()
    private val testFundId = "fund-circle-101"

    private val admin = aSession(
        uid = "usr_admin_1", email = "admin@fundcircle.app", displayName = "Admin User",
        photoUrl = null, idToken = "token-admin", activeCircleId = testFundId
    )
    private val member = aSession(
        uid = "usr_member_2", email = "member@fundcircle.app", displayName = "Member",
        photoUrl = null, idToken = "token-member", activeCircleId = testFundId
    )

    private val circle = aCircle(
        id = testFundId, name = "Uttara land fund", description = null, currency = Currency.BDT,
        adminId = "usr_admin_1", adminEmail = "admin@fundcircle.app",
        memberEmails = listOf("admin@fundcircle.app", "member@fundcircle.app"), memberCount = 2,
        totalDeposits = 95_000L, totalExpenses = 8_500L, recordedBalance = 86_500L,
        isLocked = false, createdAt = 1L
    )

    private fun entry(id: String, createdAt: Long) = aTransactionItem(
        id = id, fundId = testFundId, isExpense = false, title = "Nasrin Akter", amount = 5_000L,
        timestamp = createdAt, paymentMethod = PaymentMethod.CASH, isReversed = false, createdAt = createdAt
    )

    private fun circleMember(name: String, email: String, joinedAt: Long) = aMember(
        memberDocId = email, memberCode = "FC", email = email, name = name, role = MemberRole.MEMBER,
        status = MemberStatus.ACTIVE, totalContributed = 0L, joinedAt = joinedAt, lastActiveAt = 0L
    )

    private val circleFlow = MutableStateFlow(circle)
    private val recentFlow = MutableStateFlow(listOf(entry("old", 500L)))
    private val changedFlow = MutableStateFlow(listOf(entry("fresh", 2_000L)))
    private val membersFlow = MutableStateFlow(
        listOf(circleMember("Admin User", "admin@fundcircle.app", 1L), circleMember("Nasrin Akter", "na@x.com", 2L))
    )
    private val sessionFlow = MutableStateFlow<UserSession?>(admin)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { authRepository.userSession } returns sessionFlow
        every { observeCircleUseCase(testFundId) } returns circleFlow
        every { observeRecentTransactionsUseCase(testFundId, 5) } returns recentFlow
        every { observeEntriesChangedSinceUseCase(testFundId, any(), any()) } returns changedFlow
        every { observeCircleMembersUseCase(testFundId) } returns membersFlow
        every { lastVisitRepository.lastVisit(testFundId, any()) } returns LAST_VISIT
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(fundId: String = testFundId) = HomeViewModel(
        savedStateHandle = circleHandle(fundId = fundId),
        observeCircleUseCase = observeCircleUseCase,
        observeRecentTransactionsUseCase = observeRecentTransactionsUseCase,
        observeEntriesChangedSinceUseCase = observeEntriesChangedSinceUseCase,
        observeCircleMembersUseCase = observeCircleMembersUseCase,
        lastVisitRepository = lastVisitRepository,
        networkMonitor = networkMonitor,
        authRepository = authRepository,
        setActiveCircleUseCase = SetActiveCircleUseCase(authRepository),
        forgetActiveCircleUseCase = ForgetActiveCircleUseCase(authRepository),
        clock = clock
    )

    // --- Loading and roles ------------------------------------------------------------------

    @Test
    fun loads_circleTotalsFromTheCircleDocument_andAdminRole() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.circle?.recordedBalance).isEqualTo(86_500L)
        assertThat(state.isAdmin).isTrue()
        assertThat(state.selfEmail).isEqualTo("admin@fundcircle.app")
        assertThat(state.errorMessage).isNull()
    }

    @Test
    fun sessionRefresh_withTheSameUser_doesNotRestartHomesListeners() = runTest {
        createViewModel()
        advanceUntilIdle()

        // A new ID token, or Home marking this circle as the active one, refreshes the session.
        sessionFlow.value = admin.copy(idToken = "token-refreshed", activeCircleId = "another-circle")
        advanceUntilIdle()

        verify(exactly = 1) { observeRecentTransactionsUseCase(testFundId, 5) }
        verify(exactly = 1) { observeEntriesChangedSinceUseCase(testFundId, any(), any()) }
    }

    @Test
    fun member_isNotAdmin() = runTest {
        sessionFlow.value = member
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.isAdmin).isFalse()
    }

    @Test
    fun adminMatchedByEmail_afterOwnershipTransfer() = runTest {
        sessionFlow.value = admin.copy(uid = "another_uid")
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.isAdmin).isTrue()
    }

    @Test
    fun offlineTransition_updatesState() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()
        networkMonitor.online.value = false
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.isOffline).isTrue()
    }

    // --- New since the last visit ------------------------------------------------------------

    @Test
    fun firstOpen_showsNothingNew() = runTest {
        every { lastVisitRepository.lastVisit(testFundId, any()) } returns null
        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.lastVisit).isNull()
        assertThat(state.entries.sinceLastVisit).isEmpty()
        assertThat(state.entries.earlier.map { it.id }).containsExactly("old")
        verify(exactly = 0) { observeEntriesChangedSinceUseCase(any(), any(), any()) }
    }

    @Test
    fun firstOpen_storesVisitOnLeave() = runTest {
        every { lastVisitRepository.lastVisit(testFundId, any()) } returns null
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(HomeUiAction.LeftHome)
        advanceUntilIdle()

        verify(exactly = 1) { lastVisitRepository.markVisited(testFundId, "usr_admin_1", NOW) }
    }

    @Test
    fun withLastVisit_marksChangedEntriesNew() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.lastVisit).isEqualTo(LAST_VISIT)
        assertThat(state.entries.sinceLastVisit.map { it.id }).containsExactly("fresh")
        verify { observeEntriesChangedSinceUseCase(testFundId, LAST_VISIT, HomeEntriesBuilder.MAX_NEW + 1) }
    }

    @Test
    fun returningToHome_keepsTheSameNewEntries() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(HomeUiAction.LeftHome)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.lastVisit).isEqualTo(LAST_VISIT)
        assertThat(state.entries.sinceLastVisit.map { it.id }).containsExactly("fresh")
        verify(exactly = 1) { lastVisitRepository.lastVisit(testFundId, "usr_admin_1") }
    }

    @Test
    fun membersLine_comesFromActiveMembers() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        val line = viewModel.uiState.value.membersLine
        assertThat(line?.count).isEqualTo(2)
        assertThat(line?.initials).containsExactly("NA")
    }

    @Test
    fun returningToHome_refreshesTodaysDate() = runTest {
        var time = NOW
        val viewModel = HomeViewModel(
            savedStateHandle = circleHandle(fundId = testFundId),
            observeCircleUseCase = observeCircleUseCase,
            observeRecentTransactionsUseCase = observeRecentTransactionsUseCase,
            observeEntriesChangedSinceUseCase = observeEntriesChangedSinceUseCase,
            observeCircleMembersUseCase = observeCircleMembersUseCase,
            lastVisitRepository = lastVisitRepository,
            networkMonitor = networkMonitor,
            authRepository = authRepository,
            setActiveCircleUseCase = SetActiveCircleUseCase(authRepository),
            forgetActiveCircleUseCase = ForgetActiveCircleUseCase(authRepository),
            clock = Clock { time }
        )
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.now).isEqualTo(NOW)

        time = NOW + 86_400_000L
        viewModel.onAction(HomeUiAction.ReturnedToHome)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.now).isEqualTo(NOW + 86_400_000L)
        assertThat(viewModel.uiState.value.lastVisit).isEqualTo(LAST_VISIT)
    }

    // --- Adding entries ---------------------------------------------------------------------

    @Test
    fun canAddEntries_onlyForAdminOfUnlockedCircle() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.canAddEntries).isTrue()

        circleFlow.value = circle.copy(isLocked = true)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.canAddEntries).isFalse()

        circleFlow.value = circle
        sessionFlow.value = member
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.canAddEntries).isFalse()
    }

    @Test
    fun addEntry_emitsOpenAddEntry_onlyWhenAllowed() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.uiEffect.test {
            viewModel.onAction(HomeUiAction.AddEntry)
            assertThat(awaitItem()).isEqualTo(HomeUiEffect.OpenAddEntry(testFundId))

            circleFlow.value = circle.copy(isLocked = true)
            advanceUntilIdle()
            viewModel.onAction(HomeUiAction.AddEntry)
            advanceUntilIdle()
            expectNoEvents()
        }
    }

    // --- Navigation -------------------------------------------------------------------------

    @Test
    fun navigationActions_emitTheirEffects() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.uiEffect.test {
            viewModel.onAction(HomeUiAction.OpenAllActivity)
            assertThat(awaitItem()).isEqualTo(HomeUiEffect.NavigateToActivity)
            viewModel.onAction(HomeUiAction.OpenEntry(txId = "tx-1", isExpense = true))
            assertThat(awaitItem()).isEqualTo(HomeUiEffect.NavigateToEntry("tx-1", isExpense = true))
            viewModel.onAction(HomeUiAction.OpenMembers)
            assertThat(awaitItem()).isEqualTo(HomeUiEffect.NavigateToMembers)
            viewModel.onAction(HomeUiAction.OpenSettings)
            assertThat(awaitItem()).isEqualTo(HomeUiEffect.NavigateToSettings)
            viewModel.onAction(HomeUiAction.GoBack)
            assertThat(awaitItem()).isEqualTo(HomeUiEffect.NavigateBack)
        }
    }

    // --- Errors and lifecycle ---------------------------------------------------------------

    @Test
    fun blankFundId_setsNotFoundError() = runTest {
        val viewModel = createViewModel(fundId = "")
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.isLoading).isFalse()
        assertThat(viewModel.uiState.value.errorMessage).isEqualTo(UiText.StringResource(R.string.error_circle_not_found))
    }

    @Test
    fun lostAccess_forgetsTheCircle_soTheNextLaunchOpensYourCircles() = runTest {
        // Left on another phone, or removed by the admin: the rules now refuse the read.
        every { observeCircleUseCase(testFundId) } returns flow { throw FundCircleError.Authorization.NotAuthorized }
        createViewModel()
        advanceUntilIdle()

        coVerifyOrder {
            authRepository.setActiveCircleId(testFundId)
            authRepository.forgetActiveCircle(testFundId)
        }
    }

    @Test
    fun goneCircle_forgetsIt() = runTest {
        every { observeCircleUseCase(testFundId) } returns flow { throw FundCircleError.NotFound.ResourceNotFound }
        createViewModel()
        advanceUntilIdle()

        coVerify(exactly = 1) { authRepository.forgetActiveCircle(testFundId) }
    }

    @Test
    fun networkError_keepsTheCircleRemembered() = runTest {
        every { observeCircleUseCase(testFundId) } returns flow { throw FundCircleError.Network.OfflineNoCache }
        createViewModel()
        advanceUntilIdle()

        coVerify(exactly = 0) { authRepository.forgetActiveCircle(any()) }
    }

    @Test
    fun authorizationError_setsLocalizedMessage() = runTest {
        every { observeCircleUseCase(testFundId) } returns flow { throw FundCircleError.Authorization.NotCircleMember }
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.errorMessage).isEqualTo(UiText.StringResource(R.string.error_not_authorized))
    }

    @Test
    fun dismissError_thenRefresh_reloads() = runTest {
        every { observeCircleUseCase(testFundId) } returns flow { throw RuntimeException("Stream failed") }
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.onAction(HomeUiAction.DismissError)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.errorMessage).isNull()

        every { observeCircleUseCase(testFundId) } returns circleFlow
        viewModel.onAction(HomeUiAction.Refresh)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.circle).isEqualTo(circle)
    }

    @Test
    fun launch_persistsActiveCircleId() = runTest {
        createViewModel()
        advanceUntilIdle()
        coVerify(exactly = 1) { authRepository.setActiveCircleId(testFundId) }
    }

    private companion object {
        const val LAST_VISIT = 1_000L
        const val NOW = 9_000L
    }

    @Test
    fun membersLine_countsTheStoredTotal_notTheLoadedList() = runTest {
        // The circle says 7 members (as Your circles shows); only 2 member documents have arrived.
        circleFlow.value = circle.copy(memberCount = 7)
        val viewModel = createViewModel()
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.membersLine?.count).isEqualTo(7)
    }
}

