package com.fundcircle.app.presentation.screens.account

import app.cash.turbine.test
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.CircleInDeletion
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.DeletionCase
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.repository.LocalDataEraser
import com.fundcircle.app.domain.usecase.DeleteAccountUseCase
import com.fundcircle.app.domain.usecase.LoadDeletionPlanUseCase
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DeleteAccountViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val loadPlan: LoadDeletionPlanUseCase = mockk()
    private val deleteAccount: DeleteAccountUseCase = mockk()
    private val online = MutableStateFlow(true)
    private val eraser: LocalDataEraser = mockk(relaxed = true)
    private val network: NetworkMonitor = mockk { every { isOnline } returns online }

    private fun circle(id: String) = FundCircle(id, id, null, Currency.BDT, "me", "me@x.com", listOf("me@x.com"), 1, 0L, 0L, 0L, false, 1L)
    private val nasrin = CircleMember("n", "FC-n", "n@x.com", "Nasrin", role = MemberRole.MEMBER, status = MemberStatus.ACTIVE,
        totalContributed = 0L, joinedAt = 1L, lastActiveAt = 1L)
    private val plan = listOf(
        CircleInDeletion(circle("mine"), DeletionCase.ONLY_YOURS, null),
        CircleInDeletion(circle("shared"), DeletionCase.HAND_OVER, null, candidates = listOf(nasrin))
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { loadPlan() } returns Result.success(plan)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = DeleteAccountViewModel(loadPlan, deleteAccount, eraser, network)

    @Test
    fun button_isOff_untilEveryNewAdminIsChosen() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        assertThat(vm.uiState.value.canDelete).isFalse()

        vm.onAction(DeleteAccountUiAction.PickAdmin("shared"))
        vm.onAction(DeleteAccountUiAction.AdminChosen(nasrin))

        assertThat(vm.uiState.value.chosenAdmins).containsExactly("shared", nasrin)
        assertThat(vm.uiState.value.canDelete).isTrue()
    }

    @Test
    fun button_isOff_offline() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onAction(DeleteAccountUiAction.PickAdmin("shared"))
        vm.onAction(DeleteAccountUiAction.AdminChosen(nasrin))
        online.value = false
        advanceUntilIdle()

        assertThat(vm.uiState.value.canDelete).isFalse()
    }

    @Test
    fun confirm_requestsSignIn_thenRunsDeletion_withTheChosenAdmins() = runTest(dispatcher) {
        coEvery { deleteAccount(any(), any()) } returns Result.success(Unit)
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(DeleteAccountUiAction.PickAdmin("shared"))
        vm.onAction(DeleteAccountUiAction.AdminChosen(nasrin))

        vm.uiEffect.test {
            vm.onAction(DeleteAccountUiAction.DeleteClicked)
            assertThat(vm.uiState.value.showConfirm).isTrue()
            vm.onAction(DeleteAccountUiAction.ConfirmClicked)
            assertThat(vm.uiState.value.awaitingSignIn).isTrue()

            vm.onAction(DeleteAccountUiAction.SignedIn("token"))
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(DeleteAccountUiEffect.AccountDeleted)
        }
        coVerify(exactly = 1) { deleteAccount("token", mapOf("shared" to nasrin)) }
    }

    @Test
    fun signInCancelled_runsNothing() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()

        vm.onAction(DeleteAccountUiAction.SignInCancelled)
        advanceUntilIdle()

        coVerify(exactly = 0) { deleteAccount(any(), any()) }
        assertThat(vm.uiState.value.isDeleting).isFalse()
    }

    @Test
    fun aFailure_saysTryAgain_andDeleteRunsAgain() = runTest(dispatcher) {
        coEvery { deleteAccount(any(), any()) } returns Result.failure(IllegalStateException("connection lost"))
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(DeleteAccountUiAction.PickAdmin("shared"))
        vm.onAction(DeleteAccountUiAction.AdminChosen(nasrin))

        vm.onAction(DeleteAccountUiAction.SignedIn("token"))
        advanceUntilIdle()

        assertThat(vm.uiState.value.error).isEqualTo(UiText.StringResource(R.string.delete_account_failed))
        assertThat(vm.uiState.value.isDeleting).isFalse()
        assertThat(vm.uiState.value.canDelete).isTrue()
        coEvery { deleteAccount(any(), any()) } returns Result.success(Unit)
        vm.onAction(DeleteAccountUiAction.SignedIn("token"))
        advanceUntilIdle()
        coVerify(exactly = 2) { deleteAccount(any(), any()) }
    }

    @Test
    fun success_sendsAccountDeleted() = runTest(dispatcher) {
        coEvery { deleteAccount(any(), any()) } returns Result.success(Unit)
        val vm = viewModel()
        advanceUntilIdle()

        vm.uiEffect.test {
            vm.onAction(DeleteAccountUiAction.SignedIn("token"))
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(DeleteAccountUiEffect.AccountDeleted)
        }
    }

    @Test
    fun aPlanThatFailsToLoad_offersTryAgain() = runTest(dispatcher) {
        coEvery { loadPlan() } returns Result.failure(IllegalStateException("offline"))
        val vm = viewModel()
        advanceUntilIdle()
        assertThat(vm.uiState.value.loadError).isNotNull()

        coEvery { loadPlan() } returns Result.success(plan)
        vm.onAction(DeleteAccountUiAction.RetryLoad)
        advanceUntilIdle()

        assertThat(vm.uiState.value.loadError).isNull()
        assertThat(vm.uiState.value.circles).isEqualTo(plan)
    }

    @Test
    fun success_erasesTheDevicesSavedData_beforeSayingItIsDone() = runTest(dispatcher) {
        coEvery { deleteAccount(any(), any()) } returns Result.success(Unit)
        val vm = viewModel()
        advanceUntilIdle()

        vm.uiEffect.test {
            vm.onAction(DeleteAccountUiAction.SignedIn("token"))
            advanceUntilIdle()
            coVerify(exactly = 1) { eraser.eraseCachedData() }
            assertThat(awaitItem()).isEqualTo(DeleteAccountUiEffect.AccountDeleted)
        }
    }

    @Test
    fun aFailedDeletion_keepsTheDevicesData() = runTest(dispatcher) {
        coEvery { deleteAccount(any(), any()) } returns Result.failure(IllegalStateException("no"))
        val vm = viewModel()
        advanceUntilIdle()

        vm.onAction(DeleteAccountUiAction.SignedIn("token"))
        advanceUntilIdle()

        coVerify(exactly = 0) { eraser.eraseCachedData() }
    }

    @Test
    fun aChosenAdminWhoLeft_isDroppedAfterAFailedRun() = runTest(dispatcher) {
        val rahim = nasrin.copy(memberDocId = "r", email = "r@x.com", name = "Rahim")
        coEvery { loadPlan() } returns Result.success(listOf(CircleInDeletion(circle("shared"), DeletionCase.HAND_OVER, null, candidates = listOf(nasrin, rahim))))
        coEvery { deleteAccount(any(), any()) } returns Result.failure(IllegalStateException("Rahim left"))
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(DeleteAccountUiAction.PickAdmin("shared"))
        vm.onAction(DeleteAccountUiAction.AdminChosen(rahim))
        coEvery { loadPlan() } returns Result.success(listOf(CircleInDeletion(circle("shared"), DeletionCase.HAND_OVER, null, candidates = listOf(nasrin))))

        vm.onAction(DeleteAccountUiAction.SignedIn("token"))
        advanceUntilIdle()

        // The row asks again instead of naming someone who can no longer take over.
        assertThat(vm.uiState.value.chosenAdmins).isEmpty()
        assertThat(vm.uiState.value.canDelete).isFalse()
    }

    @Test
    fun aGoogleSignInFailure_saysWhy() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        val why = UiText.StringResource(R.string.error_no_connection)

        vm.onAction(DeleteAccountUiAction.SignInFailed(why))

        assertThat(vm.uiState.value.error).isEqualTo(why)
        coVerify(exactly = 0) { deleteAccount(any(), any()) }
    }

    @Test
    fun signingInWithAnotherAccount_saysWhichToChoose() = runTest(dispatcher) {
        coEvery { deleteAccount(any(), any()) } returns Result.failure(FundCircleError.Authorization.WrongAccount)
        val vm = viewModel()
        advanceUntilIdle()

        vm.onAction(DeleteAccountUiAction.SignedIn("token"))
        advanceUntilIdle()

        assertThat(vm.uiState.value.error).isEqualTo(UiText.StringResource(R.string.delete_account_wrong_account))
    }

    // A fast double tap on the dialog's Delete asked Google twice.
    @Test
    fun confirmingTwice_asksGoogleOnce_andDeleteIsOffMeanwhile() = runTest(dispatcher) {
        val vm = viewModel()
        advanceUntilIdle()
        vm.onAction(DeleteAccountUiAction.PickAdmin("shared"))
        vm.onAction(DeleteAccountUiAction.AdminChosen(nasrin))
        vm.onAction(DeleteAccountUiAction.DeleteClicked)

        vm.onAction(DeleteAccountUiAction.ConfirmClicked)
        vm.onAction(DeleteAccountUiAction.ConfirmClicked)

        assertThat(vm.uiState.value.awaitingSignIn).isTrue()
        assertThat(vm.uiState.value.showConfirm).isFalse()
        assertThat(vm.uiState.value.canDelete).isFalse()
        vm.onAction(DeleteAccountUiAction.DeleteClicked)
        assertThat(vm.uiState.value.showConfirm).isFalse()
    }

    @Test
    fun googleAnswering_endsTheWait() = runTest(dispatcher) {
        coEvery { deleteAccount(any(), any()) } returns Result.failure(RuntimeException("x"))
        val vm = viewModel()
        advanceUntilIdle()
        for (answer in listOf(
            DeleteAccountUiAction.SignInCancelled,
            DeleteAccountUiAction.SignInFailed(UiText.DynamicString("no")),
            DeleteAccountUiAction.SignedIn("token")
        )) {
            vm.onAction(DeleteAccountUiAction.ConfirmClicked)
            assertThat(vm.uiState.value.awaitingSignIn).isTrue()
            vm.onAction(answer)
            advanceUntilIdle()
            assertThat(vm.uiState.value.awaitingSignIn).isFalse()
        }
    }
}
