package com.fundcircle.app.presentation.screens.settings

import androidx.lifecycle.SavedStateHandle
import androidx.navigation.testing.invoke
import com.fundcircle.app.presentation.navigation.ScreenRoute
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import app.cash.turbine.test
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.core.theme.AppearanceMode
import com.fundcircle.app.core.theme.ThemePreferenceManager
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.UserSession
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.repository.FundRepository
import com.fundcircle.app.domain.usecase.ToggleCircleLockUseCase
import com.fundcircle.app.domain.usecase.LeaveCircleUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleMembersUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleUseCase
import com.fundcircle.app.domain.usecase.TransferAdminOwnershipUseCase
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SettingsViewModelTest {

    private val observeCircleUseCase: ObserveCircleUseCase = mockk(relaxed = true)
    private val observeCircleMembersUseCase: ObserveCircleMembersUseCase = mockk(relaxed = true)
    private val fundRepository: FundRepository = mockk(relaxed = true)
    private val leaveCircleUseCase: LeaveCircleUseCase = mockk(relaxed = true)
    private val transferAdminOwnershipUseCase: TransferAdminOwnershipUseCase = mockk(relaxed = true)
    private val authRepository: AuthRepository = mockk(relaxed = true)
    private val themePreferenceManager: ThemePreferenceManager = mockk(relaxed = true)
    private val networkMonitor: NetworkMonitor = mockk(relaxed = true)
    private val isOnlineFlow = MutableStateFlow(true)
    private val appearanceFlow = MutableStateFlow(AppearanceMode.SYSTEM)

    private val testDispatcher = StandardTestDispatcher()
    private val testFundId = "circle-123"

    private val sampleAdminSession = UserSession(
        uid = "user-admin-1",
        email = "admin@example.com",
        displayName = "Admin User",
        photoUrl = null,
        idToken = "token",
        activeCircleId = testFundId
    )

    private val sampleMemberSession = UserSession(
        uid = "user-member-2",
        email = "member@example.com",
        displayName = "Member User",
        photoUrl = null,
        idToken = "token",
        activeCircleId = testFundId
    )

    private val sampleCircle = FundCircle(
        id = testFundId,
        name = "Green Valley Syndicate",
        currency = Currency.BDT,
        description = "Pooled capital",
        adminId = "user-admin-1",
        adminEmail = "admin@example.com",
        memberEmails = listOf("admin@example.com", "member@example.com"),
        memberCount = 2,
        totalDeposits = 1000000L,
        totalExpenses = 100000L,
        recordedBalance = 900000L,
        isLocked = false,
        createdAt = 1700000000000L
    )

    private val adminMember = CircleMember(
        memberDocId = "user-admin-1",
        memberCode = "FC-001",
        name = "Kawsar Admin",
        email = "admin@example.com",
        role = MemberRole.ADMIN,
        status = MemberStatus.ACTIVE,
        totalContributed = 600000L,
        joinedAt = 1700000000000L,
        lastActiveAt = 1700000000000L
    )

    private val regularMember = CircleMember(
        memberDocId = "user-member-2",
        memberCode = "FC-002",
        name = "Tariqul Member",
        email = "member@example.com",
        role = MemberRole.MEMBER,
        status = MemberStatus.ACTIVE,
        totalContributed = 400000L,
        joinedAt = 1700000000000L,
        lastActiveAt = 1700000000000L
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        every { observeCircleUseCase(testFundId) } returns flowOf(sampleCircle)
        every { observeCircleMembersUseCase(testFundId) } returns flowOf(listOf(adminMember, regularMember))
        every { authRepository.userSession } returns flowOf(sampleAdminSession)
        every { themePreferenceManager.appearance } returns appearanceFlow
        every { networkMonitor.isOnline } returns isOnlineFlow
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): SettingsViewModel {
        val savedStateHandle = SavedStateHandle(route = ScreenRoute.Settings(fundId = testFundId))
        return SettingsViewModel(
            savedStateHandle = savedStateHandle,
            observeCircleUseCase = observeCircleUseCase,
            observeCircleMembersUseCase = observeCircleMembersUseCase,
            toggleCircleLockUseCase = ToggleCircleLockUseCase(fundRepository),
            leaveCircleUseCase = leaveCircleUseCase,
            transferAdminOwnershipUseCase = transferAdminOwnershipUseCase,
            authRepository = authRepository,
            themePreferenceManager = themePreferenceManager,
            networkMonitor = networkMonitor
        )
    }

    @Test
    fun `initial load as Admin sets isAdmin true and populates active members for transfer`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.isAdmin).isTrue()
        assertThat(state.currentMember).isEqualTo(adminMember)
        assertThat(state.isCircleLocked).isFalse()
        // Active members excluding current user (admin)
        assertThat(state.activeMembers).containsExactly(regularMember)
    }

    @Test
    fun `initial load as Stakeholder sets isAdmin false`() = runTest {
        every { authRepository.userSession } returns flowOf(sampleMemberSession)

        val viewModel = createViewModel()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.isAdmin).isFalse()
        assertThat(state.currentMember).isEqualTo(regularMember)
    }

    @Test
    fun back_sendsNavigateBack() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.uiEffect.test {
            viewModel.onAction(SettingsUiAction.NavigateBack)
            assertThat(awaitItem()).isEqualTo(SettingsUiEffect.NavigateBack)
        }
    }

    @Test
    fun `ClickMyProfile sends NavigateToProfile effect`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.uiEffect.test {
            viewModel.onAction(SettingsUiAction.ClickMyProfile)
            advanceUntilIdle()

            val effect = awaitItem()
            assertThat(effect).isEqualTo(SettingsUiEffect.NavigateToProfile(testFundId))
        }
    }

    @Test
    fun leave_asAdmin_explainsAndWritesNothing() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.uiEffect.test {
            viewModel.onAction(SettingsUiAction.OpenLeaveDialog)
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(SettingsUiEffect.ShowSnackbar(UiText.StringResource(R.string.settings_leave_admin)))
        }
        assertThat(viewModel.uiState.value.showLeaveDialog).isFalse()
        coVerify(exactly = 0) { leaveCircleUseCase(any(), any(), any()) }
    }

    @Test
    fun leave_asMember_confirmThenGoesToYourCircles() = runTest {
        every { authRepository.userSession } returns flowOf(sampleMemberSession)
        coEvery { leaveCircleUseCase(testFundId, regularMember, sampleCircle) } returns Result.success(Unit)

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(SettingsUiAction.OpenLeaveDialog)
        assertThat(viewModel.uiState.value.showLeaveDialog).isTrue()

        viewModel.uiEffect.test {
            viewModel.onAction(SettingsUiAction.ConfirmLeaveCircle)
            advanceUntilIdle()
            // Straight to Your circles: nothing waits on a message first (a wait let Back land on the circle just left).
            assertThat(awaitItem()).isEqualTo(SettingsUiEffect.NavigateToHub)
            expectNoEvents()
        }
        coVerify(exactly = 1) { leaveCircleUseCase(testFundId, regularMember, sampleCircle) }
    }

    @Test
    fun `Invited stakeholder leaves using their member document id, not their auth uid`() = runTest {
        val invitedMember = regularMember.copy(memberDocId = "invite-uuid-9")
        every { observeCircleMembersUseCase(testFundId) } returns flowOf(listOf(adminMember, invitedMember))
        every { authRepository.userSession } returns flowOf(sampleMemberSession)
        coEvery { leaveCircleUseCase(testFundId, invitedMember, sampleCircle) } returns Result.success(Unit)

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(SettingsUiAction.OpenLeaveDialog)
        viewModel.onAction(SettingsUiAction.ConfirmLeaveCircle)
        advanceUntilIdle()

        coVerify(exactly = 1) { leaveCircleUseCase(testFundId, invitedMember, sampleCircle) }
    }

    @Test
    fun leave_withoutAMemberRecord_writesNothingAndSaysItFailed() = runTest {
        every { authRepository.userSession } returns flowOf(sampleMemberSession)
        every { observeCircleMembersUseCase(testFundId) } returns flowOf(listOf(adminMember))
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(SettingsUiAction.OpenLeaveDialog)
        viewModel.uiEffect.test {
            viewModel.onAction(SettingsUiAction.ConfirmLeaveCircle)
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(SettingsUiEffect.ShowSnackbar(UiText.StringResource(R.string.settings_error_leave)))
        }
        coVerify(exactly = 0) { leaveCircleUseCase(any(), any(), any()) }
    }

    @Test
    fun transfer_byAdminWithAGeneratedMemberId_sendsTheirMemberDocumentId() = runTest {
        // An admin who received the role by transfer was invited by email: their member document,
        // and circle.adminId, hold a generated ID, not their Auth UID.
        val invitedAdmin = adminMember.copy(memberDocId = "invite-uuid-1")
        val circle = sampleCircle.copy(adminId = "invite-uuid-1")
        every { observeCircleUseCase(testFundId) } returns flowOf(circle)
        every { observeCircleMembersUseCase(testFundId) } returns flowOf(listOf(invitedAdmin, regularMember))
        every { authRepository.userSession } returns flowOf(sampleAdminSession.copy(uid = "auth-uid-of-admin"))
        coEvery { transferAdminOwnershipUseCase(any(), any(), any(), any(), any()) } returns Result.success(Unit)
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.activeMembers).containsExactly(regularMember)

        viewModel.onAction(SettingsUiAction.ChooseNewAdmin(regularMember))
        viewModel.onAction(SettingsUiAction.ConfirmTransferAdmin)
        advanceUntilIdle()

        coVerify(exactly = 1) {
            transferAdminOwnershipUseCase(testFundId, "invite-uuid-1", "user-member-2", "member@example.com", circle)
        }
    }

    @Test
    fun transferSheet_listsActiveMembersOtherThanYou() = runTest {
        val left = regularMember.copy(memberDocId = "user-left", email = "left@example.com", status = MemberStatus.LEFT)
        every { observeCircleMembersUseCase(testFundId) } returns flowOf(listOf(adminMember, regularMember, left))
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(SettingsUiAction.OpenTransferSheet)
        assertThat(viewModel.uiState.value.showTransferSheet).isTrue()
        assertThat(viewModel.uiState.value.activeMembers).containsExactly(regularMember)
    }

    @Test
    fun transfer_chooseThenConfirm_sendsThatMember() = runTest {
        coEvery {
            transferAdminOwnershipUseCase(testFundId, "user-admin-1", "user-member-2", "member@example.com", sampleCircle)
        } returns Result.success(Unit)
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(SettingsUiAction.OpenTransferSheet)
        viewModel.onAction(SettingsUiAction.ChooseNewAdmin(regularMember))
        assertThat(viewModel.uiState.value.showTransferSheet).isFalse()
        assertThat(viewModel.uiState.value.transferTo).isEqualTo(regularMember)

        viewModel.onAction(SettingsUiAction.ConfirmTransferAdmin)
        advanceUntilIdle()
        coVerify(exactly = 1) {
            transferAdminOwnershipUseCase(testFundId, "user-admin-1", "user-member-2", "member@example.com", sampleCircle)
        }
    }

    @Test
    fun transfer_chooseThenSheetCloses_keepsTheChoiceForTheConfirmation() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.onAction(SettingsUiAction.OpenTransferSheet)
        // The sheet reports the choice, then closes itself.
        viewModel.onAction(SettingsUiAction.ChooseNewAdmin(regularMember))
        viewModel.onAction(SettingsUiAction.DismissTransfer)

        assertThat(viewModel.uiState.value.showTransferSheet).isFalse()
        assertThat(viewModel.uiState.value.transferTo).isEqualTo(regularMember)
    }

    @Test
    fun transfer_success_hidesAdminPanel() = runTest {
        coEvery { transferAdminOwnershipUseCase(any(), any(), any(), any(), any()) } returns Result.success(Unit)
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.onAction(SettingsUiAction.ChooseNewAdmin(regularMember))

        viewModel.uiEffect.test {
            viewModel.onAction(SettingsUiAction.ConfirmTransferAdmin)
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(
                SettingsUiEffect.ShowSnackbar(UiText.StringResource(R.string.settings_transferred, "Tariqul Member"))
            )
        }
        assertThat(viewModel.uiState.value.isAdmin).isFalse()
        assertThat(viewModel.uiState.value.transferTo).isNull()
    }

    @Test
    fun lock_confirmTwice_writesOnce() = runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<Result<Unit>>()
        coEvery { fundRepository.toggleCircleLock(testFundId, true) } coAnswers { gate.await() }
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(SettingsUiAction.OpenLockDialog)
        viewModel.onAction(SettingsUiAction.ConfirmToggleCircleLock)
        viewModel.onAction(SettingsUiAction.ConfirmToggleCircleLock)
        gate.complete(Result.success(Unit))
        advanceUntilIdle()

        coVerify(exactly = 1) { fundRepository.toggleCircleLock(testFundId, true) }
    }

    @Test
    fun failures_neverShowRawMessages() = runTest {
        coEvery { fundRepository.toggleCircleLock(any(), any()) } returns Result.failure(RuntimeException("PERMISSION_DENIED"))
        coEvery { transferAdminOwnershipUseCase(any(), any(), any(), any(), any()) } returns Result.failure(RuntimeException("x"))
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.uiEffect.test {
            viewModel.onAction(SettingsUiAction.OpenLockDialog)
            viewModel.onAction(SettingsUiAction.ConfirmToggleCircleLock)
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(SettingsUiEffect.ShowSnackbar(UiText.StringResource(R.string.settings_error_lock)))

            viewModel.onAction(SettingsUiAction.ChooseNewAdmin(regularMember))
            viewModel.onAction(SettingsUiAction.ConfirmTransferAdmin)
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(SettingsUiEffect.ShowSnackbar(UiText.StringResource(R.string.settings_error_transfer)))
        }
        assertThat(viewModel.uiState.value.lockDialog).isNull()
        assertThat(viewModel.uiState.value.transferTo).isNull()
    }

    @Test
    fun loadFailure_setsLoadError_andRetryReloads() = runTest {
        every { observeCircleUseCase(testFundId) } returns kotlinx.coroutines.flow.flow { throw IllegalStateException("denied") }
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.loadError).isEqualTo(UiText.StringResource(R.string.settings_error_loading))

        every { observeCircleUseCase(testFundId) } returns flowOf(sampleCircle)
        viewModel.onAction(SettingsUiAction.Retry)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.loadError).isNull()
        assertThat(viewModel.uiState.value.circle).isEqualTo(sampleCircle)
    }

    @Test
    fun `Toggle circle lock goes through the use case and updates isCircleLocked`() = runTest {
        coEvery { fundRepository.toggleCircleLock(testFundId, true) } returns Result.success(Unit)

        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(SettingsUiAction.OpenLockDialog)
        assertThat(viewModel.uiState.value.lockDialog).isEqualTo(LockDialog.LOCK)

        viewModel.uiEffect.test {
            viewModel.onAction(SettingsUiAction.ConfirmToggleCircleLock)
            advanceUntilIdle()

            assertThat(awaitItem()).isEqualTo(SettingsUiEffect.ShowSnackbar(UiText.StringResource(R.string.settings_locked)))
            assertThat(viewModel.uiState.value.isCircleLocked).isTrue()
            assertThat(viewModel.uiState.value.lockDialog).isNull()
        }

        coVerify(exactly = 1) { fundRepository.toggleCircleLock(testFundId, true) }
    }

    @Test
    fun `SetAppearance delegates to ThemePreferenceManager and state follows the saved mode`() = runTest {
        every { themePreferenceManager.setAppearance(any()) } answers { appearanceFlow.value = firstArg() }

        val viewModel = createViewModel()
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.appearance).isEqualTo(AppearanceMode.SYSTEM)

        viewModel.onAction(SettingsUiAction.SetAppearance(AppearanceMode.DARK))
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.appearance).isEqualTo(AppearanceMode.DARK)

        viewModel.onAction(SettingsUiAction.SetAppearance(AppearanceMode.LIGHT))
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.appearance).isEqualTo(AppearanceMode.LIGHT)

        verify(exactly = 1) { themePreferenceManager.setAppearance(AppearanceMode.DARK) }
        verify(exactly = 1) { themePreferenceManager.setAppearance(AppearanceMode.LIGHT) }
    }

    @Test
    fun `offline state follows the network monitor so the sync badge can switch to OFFLINE`() = runTest {
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.isOffline).isFalse()

        isOnlineFlow.value = false
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.isOffline).isTrue()

        isOnlineFlow.value = true
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.isOffline).isFalse()
    }

    @Test
    fun lockDialog_keepsItsAction_whenTheCircleChangesWhileItIsOpen() = runTest {
        val circleFlow = MutableStateFlow(sampleCircle.copy(isLocked = false))
        every { observeCircleUseCase(testFundId) } returns circleFlow
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(SettingsUiAction.OpenLockDialog)
        // The local write (or another device) flips the circle before the dialog closes.
        circleFlow.value = sampleCircle.copy(isLocked = true)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.lockDialog).isEqualTo(LockDialog.LOCK)
    }

    @Test
    fun confirmingLock_locks_evenIfTheCircleFlippedFirst() = runTest {
        val circleFlow = MutableStateFlow(sampleCircle.copy(isLocked = false))
        every { observeCircleUseCase(testFundId) } returns circleFlow
        coEvery { fundRepository.toggleCircleLock(any(), any()) } returns Result.success(Unit)
        val viewModel = createViewModel()
        advanceUntilIdle()

        viewModel.onAction(SettingsUiAction.OpenLockDialog)
        circleFlow.value = sampleCircle.copy(isLocked = true)
        advanceUntilIdle()
        viewModel.onAction(SettingsUiAction.ConfirmToggleCircleLock)
        advanceUntilIdle()

        coVerify(exactly = 1) { fundRepository.toggleCircleLock(testFundId, true) }
    }
}
