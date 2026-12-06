package com.fundcircle.app.presentation.screens.members

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.usecase.AddMemberUseCase
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddMemberViewModelTest {

    private val addMemberUseCase: AddMemberUseCase = mockk(relaxed = true)
    private val testDispatcher = StandardTestDispatcher()
    private val fundId = "fund-test-101"

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel() = AddMemberViewModel(
        addMemberUseCase = addMemberUseCase,
        savedStateHandle = SavedStateHandle(mapOf("fundId" to fundId))
    )

    private fun AddMemberViewModel.fill(name: String = "Tariqul Islam", phone: String = "01712345678", email: String = "tariqul@gmail.com") {
        onAction(AddMemberUiAction.NameChanged(name))
        onAction(AddMemberUiAction.PhoneChanged(phone))
        onAction(AddMemberUiAction.EmailChanged(email))
    }

    @Test
    fun submit_whenInvalidInputs_showsEachRowsError() = runTest {
        val viewModel = createViewModel()
        viewModel.fill(name = "", phone = "123", email = "not-email")

        viewModel.onAction(AddMemberUiAction.Submit)

        val state = viewModel.uiState.value
        assertThat(state.nameError).isEqualTo(UiText.StringResource(R.string.add_member_error_name))
        assertThat(state.phoneError).isEqualTo(UiText.StringResource(R.string.add_member_error_phone))
        assertThat(state.emailError).isEqualTo(UiText.StringResource(R.string.add_member_error_email))
        assertThat(state.isSubmitting).isFalse()
        coVerify(exactly = 0) { addMemberUseCase(any(), any(), any(), any()) }
    }

    @Test
    fun editing_clearsNoErrorBeforeSave() = runTest {
        val viewModel = createViewModel()
        viewModel.fill(name = "A", phone = "1", email = "x")
        val state = viewModel.uiState.value
        assertThat(listOf(state.nameError, state.phoneError, state.emailError)).containsExactly(null, null, null)
    }

    @Test
    fun success_sendsAddedWithPlainName() = runTest {
        coEvery { addMemberUseCase(fundId, "Tariqul Islam", "01712345678", "tariqul@gmail.com") } returns Result.success(Unit)
        val viewModel = createViewModel()
        viewModel.fill()

        viewModel.uiEffect.test {
            viewModel.onAction(AddMemberUiAction.Submit)
            advanceUntilIdle()
            assertThat(awaitItem()).isEqualTo(
                AddMemberUiEffect.MemberAdded(UiText.StringResource(R.string.add_member_done, "Tariqul Islam"))
            )
        }
        assertThat(viewModel.uiState.value.isSubmitting).isFalse()
    }

    @Test
    fun submit_twice_addsOnce() = runTest {
        val gate = CompletableDeferred<Result<Unit>>()
        coEvery { addMemberUseCase(any(), any(), any(), any()) } coAnswers { gate.await() }
        val viewModel = createViewModel()
        viewModel.fill()

        viewModel.onAction(AddMemberUiAction.Submit)
        viewModel.onAction(AddMemberUiAction.Submit)
        gate.complete(Result.success(Unit))
        advanceUntilIdle()

        coVerify(exactly = 1) { addMemberUseCase(any(), any(), any(), any()) }
    }

    @Test
    fun phoneInput_clampedTo11Digits() = runTest {
        val viewModel = createViewModel()
        viewModel.onAction(AddMemberUiAction.PhoneChanged("01712345678999"))
        assertThat(viewModel.uiState.value.phone).isEqualTo("01712345678")
    }

    @Test
    fun duplicate_showsOnTheGmailRow() = runTest {
        coEvery { addMemberUseCase(any(), any(), any(), any()) } returns
            Result.failure(FundCircleError.Conflict.DuplicateEntry("Already exists"))
        val viewModel = createViewModel()
        viewModel.fill(email = "duplicate@gmail.com")

        viewModel.onAction(AddMemberUiAction.Submit)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.emailError).isEqualTo(UiText.StringResource(R.string.add_member_error_duplicate))
        assertThat(viewModel.uiState.value.generalError).isNull()
    }

    @Test
    fun personInFiveCircles_showsOnTheGmailRow() = runTest {
        coEvery { addMemberUseCase(any(), any(), any(), any()) } returns
            Result.failure(FundCircleError.Business.MemberCircleLimitReached)
        val viewModel = createViewModel()
        viewModel.fill()

        viewModel.onAction(AddMemberUiAction.Submit)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.emailError).isEqualTo(UiText.StringResource(R.string.add_member_error_circle_limit))
        assertThat(viewModel.uiState.value.generalError).isNull()
    }

    @Test
    fun membersNotLoaded_saysToCheckTheConnection() = runTest {
        coEvery { addMemberUseCase(any(), any(), any(), any()) } returns Result.failure(FundCircleError.Network.OfflineNoCache)
        val viewModel = createViewModel()
        viewModel.fill()

        viewModel.onAction(AddMemberUiAction.Submit)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.generalError).isEqualTo(UiText.StringResource(R.string.error_network_retry))
    }

    @Test
    fun unknownFailure_neverShowsRawMessage() = runTest {
        coEvery { addMemberUseCase(any(), any(), any(), any()) } returns Result.failure(RuntimeException("boom"))
        val viewModel = createViewModel()
        viewModel.fill()

        viewModel.onAction(AddMemberUiAction.Submit)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value.generalError).isEqualTo(UiText.StringResource(R.string.new_entry_error_save))
    }

    @Test
    fun success_clearsTheForm_forTheNextMember() = runTest {
        coEvery { addMemberUseCase(any(), any(), any(), any()) } returns Result.success(Unit)
        val viewModel = createViewModel()
        viewModel.fill()
        viewModel.onAction(AddMemberUiAction.Submit)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(listOf(state.name, state.email, state.phone)).containsExactly("", "", "")
    }

    @Test
    fun opening_again_startsEmpty() = runTest {
        val viewModel = createViewModel()
        viewModel.fill(name = "A")
        viewModel.onAction(AddMemberUiAction.Submit) // leaves row errors behind
        viewModel.onAction(AddMemberUiAction.Init(fundId))

        val state = viewModel.uiState.value
        assertThat(state.name).isEmpty()
        assertThat(listOf(state.nameError, state.emailError, state.phoneError, state.generalError))
            .containsExactly(null, null, null, null)
    }
}
