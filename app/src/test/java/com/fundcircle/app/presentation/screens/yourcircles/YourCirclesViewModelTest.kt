package com.fundcircle.app.presentation.screens.yourcircles

import app.cash.turbine.test
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.UserSession
import com.fundcircle.app.domain.usecase.ObserveAuthStateUseCase
import com.fundcircle.app.domain.usecase.ObserveUserCirclesUseCase
import com.fundcircle.app.domain.usecase.SetActiveCircleUseCase
import com.fundcircle.app.domain.usecase.SignOutUseCase
import com.fundcircle.app.testutil.FakeNetworkMonitor
import com.fundcircle.app.testutil.aCircle
import com.fundcircle.app.testutil.aSession
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class YourCirclesViewModelTest {

    private val observeUserCirclesUseCase: ObserveUserCirclesUseCase = mockk(relaxed = true)
    private val observeAuthStateUseCase: ObserveAuthStateUseCase = mockk(relaxed = true)
    private val setActiveCircleUseCase: SetActiveCircleUseCase = mockk(relaxed = true)
    private val networkMonitor = FakeNetworkMonitor()
    private val signOutUseCase: SignOutUseCase = mockk(relaxed = true)

    private val circlesFlow = MutableStateFlow<List<FundCircle>>(emptyList())
    private val userSessionFlow = MutableStateFlow<UserSession?>(null)
    private val testDispatcher = StandardTestDispatcher()

    private lateinit var viewModel: YourCirclesViewModel

    private val sampleUser = aSession(
        uid = "uid_admin",
        email = "kawsar@example.com",
        displayName = "Kawsar",
        photoUrl = null,
        idToken = "token",
        activeCircleId = "circle-1"
    )

    private val managedCircle = aCircle(
        id = "circle-1",
        name = "Apex Syndicate",
        description = "Managed circle",
        currency = Currency.BDT,
        adminId = "uid_admin",
        adminEmail = "kawsar@example.com",
        memberEmails = listOf("kawsar@example.com"),
        memberCount = 5,
        totalDeposits = 100000L,
        totalExpenses = 10000L,
        recordedBalance = 90000L,
        isLocked = false,
        createdAt = 1000L
    )

    private val joinedCircle = aCircle(
        id = "circle-2",
        name = "Friend Syndicate",
        description = "Joined circle",
        currency = Currency.USD,
        adminId = "uid_other",
        adminEmail = "other@example.com",
        memberEmails = listOf("other@example.com", "kawsar@example.com"),
        memberCount = 10,
        totalDeposits = 50000L,
        totalExpenses = 2000L,
        recordedBalance = 48000L,
        isLocked = true,
        createdAt = 2000L
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { observeUserCirclesUseCase() } returns circlesFlow
        every { observeAuthStateUseCase() } returns userSessionFlow

        userSessionFlow.value = sampleUser
        circlesFlow.value = listOf(managedCircle, joinedCircle)

        viewModel = YourCirclesViewModel(
            observeUserCirclesUseCase = observeUserCirclesUseCase,
            observeAuthStateUseCase = observeAuthStateUseCase,
            setActiveCircleUseCase = setActiveCircleUseCase,
            networkMonitor = networkMonitor,
            signOutUseCase = signOutUseCase
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun signOutClicked_onlyAsksForConfirmation() = runTest {
        viewModel.uiEffect.test {
            viewModel.onAction(YourCirclesUiAction.SignOutClicked)
            testDispatcher.scheduler.advanceUntilIdle()

            assertThat(viewModel.uiState.value.showSignOutConfirm).isTrue()
            coVerify(exactly = 0) { signOutUseCase() }
            expectNoEvents()
        }
    }

    @Test
    fun dismissSignOut_closesTheDialogWithoutSigningOut() = runTest {
        viewModel.onAction(YourCirclesUiAction.SignOutClicked)
        viewModel.onAction(YourCirclesUiAction.DismissSignOut)
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.showSignOutConfirm).isFalse()
        coVerify(exactly = 0) { signOutUseCase() }
    }

    @Test
    fun confirmSignOut_signsOutAndEmitsSignedOut() = runTest {
        coEvery { signOutUseCase() } returns Result.success(Unit)

        viewModel.uiEffect.test {
            viewModel.onAction(YourCirclesUiAction.SignOutClicked)
            viewModel.onAction(YourCirclesUiAction.ConfirmSignOut)
            testDispatcher.scheduler.advanceUntilIdle()

            coVerify(exactly = 1) { signOutUseCase() }
            assertThat(awaitItem()).isEqualTo(YourCirclesUiEffect.SignedOut)
            assertThat(viewModel.uiState.value.showSignOutConfirm).isFalse()
            assertThat(viewModel.uiState.value.isSigningOut).isFalse()
        }
    }

    @Test
    fun confirmSignOut_whenSignOutFails_staysOnYourCirclesAndShowsAnError() = runTest {
        coEvery { signOutUseCase() } returns Result.failure(IllegalStateException("boom"))

        viewModel.uiEffect.test {
            viewModel.onAction(YourCirclesUiAction.SignOutClicked)
            viewModel.onAction(YourCirclesUiAction.ConfirmSignOut)
            testDispatcher.scheduler.advanceUntilIdle()

            assertThat(awaitItem()).isEqualTo(
                YourCirclesUiEffect.ShowSnackbar(UiText.StringResource(R.string.your_circles_sign_out_failed))
            )
            expectNoEvents()
            assertThat(viewModel.uiState.value.showSignOutConfirm).isFalse()
        }
    }

    @Test
    fun confirmSignOut_withUnsyncedChanges_warnsInsteadOfSigningOut() = runTest {
        coEvery { signOutUseCase(evenIfUnsynced = false) } returns Result.failure(FundCircleError.Business.UnsyncedChanges)

        viewModel.uiEffect.test {
            viewModel.onAction(YourCirclesUiAction.SignOutClicked)
            viewModel.onAction(YourCirclesUiAction.ConfirmSignOut)
            testDispatcher.scheduler.advanceUntilIdle()

            expectNoEvents()
            val state = viewModel.uiState.value
            assertThat(state.showSignOutConfirm).isFalse()
            assertThat(state.showUnsyncedWarning).isTrue()
            assertThat(state.isSigningOut).isFalse()
        }
    }

    @Test
    fun signOutAnyway_signsOutEvenWithUnsyncedChanges() = runTest {
        coEvery { signOutUseCase(evenIfUnsynced = false) } returns Result.failure(FundCircleError.Business.UnsyncedChanges)
        coEvery { signOutUseCase(evenIfUnsynced = true) } returns Result.success(Unit)

        viewModel.uiEffect.test {
            viewModel.onAction(YourCirclesUiAction.SignOutClicked)
            viewModel.onAction(YourCirclesUiAction.ConfirmSignOut)
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.onAction(YourCirclesUiAction.SignOutAnyway)
            testDispatcher.scheduler.advanceUntilIdle()

            assertThat(awaitItem()).isEqualTo(YourCirclesUiEffect.SignedOut)
            coVerify(exactly = 1) { signOutUseCase(evenIfUnsynced = true) }
            assertThat(viewModel.uiState.value.showUnsyncedWarning).isFalse()
        }
    }

    @Test
    fun dismissingTheUnsyncedWarning_keepsYouSignedIn() = runTest {
        coEvery { signOutUseCase(evenIfUnsynced = false) } returns Result.failure(FundCircleError.Business.UnsyncedChanges)
        viewModel.onAction(YourCirclesUiAction.SignOutClicked)
        viewModel.onAction(YourCirclesUiAction.ConfirmSignOut)
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onAction(YourCirclesUiAction.DismissSignOut)

        assertThat(viewModel.uiState.value.showUnsyncedWarning).isFalse()
        coVerify(exactly = 0) { signOutUseCase(evenIfUnsynced = true) }
    }

    @Test
    fun confirmSignOut_tappedTwice_signsOutOnce() = runTest {
        coEvery { signOutUseCase() } returns Result.success(Unit)

        viewModel.onAction(YourCirclesUiAction.SignOutClicked)
        viewModel.onAction(YourCirclesUiAction.ConfirmSignOut)
        viewModel.onAction(YourCirclesUiAction.ConfirmSignOut)
        testDispatcher.scheduler.advanceUntilIdle()

        coVerify(exactly = 1) { signOutUseCase() }
    }

    @Test
    fun circleTransferredToUserByEmail_isListedAsManaged() = runTest {
        val transferred = joinedCircle.copy(id = "circle-3", adminId = "invite-uuid", adminEmail = "Kawsar@Example.com")
        circlesFlow.value = listOf(managedCircle, joinedCircle, transferred)
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.managedCircles).containsExactly(managedCircle, transferred)
        assertThat(state.joinedCircles).containsExactly(joinedCircle)
    }

    @Test
    fun initialState_segregatesManagedAndJoinedCircles() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.managedCircles).containsExactly(managedCircle)
        assertThat(state.joinedCircles).containsExactly(joinedCircle)
        assertThat(state.totalCircleCount).isEqualTo(2)
        assertThat(state.activeCircleId).isEqualTo("circle-1")
        assertThat(state.canCreateMoreCircles).isTrue()
        assertThat(state.isEmpty).isFalse()
    }

    @Test
    fun circles_areOneList_managedFirst_thenByName() = runTest {
        val zeta = managedCircle.copy(id = "c-z", name = "Zeta fund")
        val alpha = joinedCircle.copy(id = "c-a", name = "Alpha fund")
        circlesFlow.value = listOf(joinedCircle, zeta, alpha, managedCircle)
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.circles.map { it.id })
            .containsExactly("circle-1", "c-z", "c-a", "circle-2").inOrder()
    }

    @Test
    fun circleItem_carriesCountRoleLockAndBalance() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()

        val (managed, joined) = viewModel.uiState.value.circles
        assertThat(managed).isEqualTo(
            CircleListItem(id = "circle-1", name = "Apex Syndicate", memberCount = 5, isManagedByMe = true, isLocked = false, balance = "৳90,000")
        )
        assertThat(joined).isEqualTo(
            CircleListItem(id = "circle-2", name = "Friend Syndicate", memberCount = 10, isManagedByMe = false, isLocked = true, balance = "$48,000")
        )
        assertThat(viewModel.uiState.value.accountEmail).isEqualTo("kawsar@example.com")
    }

    @Test
    fun openAccount_showsSheet_dismissHidesIt() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.onAction(YourCirclesUiAction.OpenAccount)
        assertThat(viewModel.uiState.value.showAccountSheet).isTrue()
        viewModel.onAction(YourCirclesUiAction.DismissAccount)
        assertThat(viewModel.uiState.value.showAccountSheet).isFalse()
    }

    @Test
    fun networkOffline_updatesIsOfflineState() = runTest {
        networkMonitor.online.value = false
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.isOffline).isTrue()
    }

    @Test
    fun circleSelected_persistsActiveCircleAndNavigatesToDashboard() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()

        coEvery { setActiveCircleUseCase("circle-2") } returns Result.success(Unit)

        viewModel.uiEffect.test {
            viewModel.onAction(YourCirclesUiAction.CircleSelected("circle-2"))

            val effect = awaitItem()
            assertThat(effect).isEqualTo(YourCirclesUiEffect.NavigateToHome("circle-2"))
            coVerify(exactly = 1) { setActiveCircleUseCase("circle-2") }
        }
    }

    @Test
    fun createCircleClicked_whenUnder5Circles_emitsNavigateToCreateCircle() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()

        viewModel.uiEffect.test {
            viewModel.onAction(YourCirclesUiAction.CreateCircleClicked)

            val effect = awaitItem()
            assertThat(effect).isEqualTo(YourCirclesUiEffect.NavigateToCreateCircle)
        }
    }

    @Test
    fun createCircleClicked_when5CirclesExist_emitsLimitReachedSnackbar() = runTest {
        val fiveCircles = List(5) { i ->
            managedCircle.copy(id = "c-$i")
        }
        circlesFlow.value = fiveCircles
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.totalCircleCount).isEqualTo(5)
        assertThat(viewModel.uiState.value.canCreateMoreCircles).isFalse()

        viewModel.uiEffect.test {
            viewModel.onAction(YourCirclesUiAction.CreateCircleClicked)

            val effect = awaitItem()
            assertThat(effect).isInstanceOf(YourCirclesUiEffect.ShowSnackbar::class.java)
            val snackbar = effect as YourCirclesUiEffect.ShowSnackbar
            assertThat(snackbar.message).isEqualTo(UiText.StringResource(R.string.your_circles_limit_reached_toast))
        }
    }

    @Test
    fun dismissError_clearsErrorMessage() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()
        viewModel.onAction(YourCirclesUiAction.DismissError)
        assertThat(viewModel.uiState.value.errorMessage).isNull()
    }

    @Test
    fun refreshTriggered_reloadsCirclesAndSession() = runTest {
        testDispatcher.scheduler.advanceUntilIdle()

        val updatedManagedCircle = managedCircle.copy(name = "Updated Apex")
        circlesFlow.value = listOf(updatedManagedCircle)

        viewModel.onAction(YourCirclesUiAction.RefreshTriggered)
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.managedCircles).containsExactly(updatedManagedCircle)
    }

    @Test
    fun deleteAccountClicked_closesTheSheet_andOpensDeleteAccount() = runTest {
        viewModel.onAction(YourCirclesUiAction.OpenAccount)

        viewModel.uiEffect.test {
            viewModel.onAction(YourCirclesUiAction.DeleteAccountClicked)
            assertThat(awaitItem()).isEqualTo(YourCirclesUiEffect.NavigateToDeleteAccount)
        }
        assertThat(viewModel.uiState.value.showAccountSheet).isFalse()
    }
}
