package com.fundcircle.app.presentation.screens.create

import app.cash.turbine.test
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.usecase.CreateCircleUseCase
import com.fundcircle.app.domain.usecase.SetActiveCircleUseCase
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
class CreateCircleViewModelTest {

    private val createCircleUseCase: CreateCircleUseCase = mockk(relaxed = true)
    private val setActiveCircleUseCase: SetActiveCircleUseCase = mockk(relaxed = true)
    private val networkMonitor: NetworkMonitor = mockk(relaxed = true)
    private val isOnlineFlow = MutableStateFlow(true)
    private val testDispatcher = StandardTestDispatcher()

    private lateinit var viewModel: CreateCircleViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { networkMonitor.isOnline } returns isOnlineFlow
        viewModel = CreateCircleViewModel(
            createCircleUseCase = createCircleUseCase,
            setActiveCircleUseCase = setActiveCircleUseCase,
            networkMonitor = networkMonitor
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun networkOffline_updatesIsOfflineState() = runTest {
        isOnlineFlow.value = false
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.isOffline).isTrue()
    }

    @Test
    fun typing_aShortName_showsNoErrorUntilCreate() = runTest {
        viewModel.onAction(CreateCircleUiAction.NameChanged("A"))
        assertThat(viewModel.uiState.value.name).isEqualTo("A")
        assertThat(viewModel.uiState.value.nameError).isNull()
        assertThat(viewModel.uiState.value.isCreateEnabled).isTrue()

        viewModel.onAction(CreateCircleUiAction.CreateClicked)
        assertThat(viewModel.uiState.value.nameError).isEqualTo(UiText.StringResource(R.string.new_circle_error_name))

        viewModel.onAction(CreateCircleUiAction.NameChanged("Ap"))
        assertThat(viewModel.uiState.value.nameError).isNull()
    }

    @Test
    fun currencySelected_updatesCurrency() = runTest {
        viewModel.onAction(CreateCircleUiAction.CurrencySelected(Currency.USD))
        assertThat(viewModel.uiState.value.currency).isEqualTo(Currency.USD)
    }

    @Test
    fun longDescription_isCutTo250_soItCanStillBeCreated() = runTest {
        coEvery { createCircleUseCase(any(), any(), any()) } returns Result.success("fund-1")
        coEvery { setActiveCircleUseCase(any()) } returns Result.success(Unit)
        viewModel.onAction(CreateCircleUiAction.NameChanged("Land fund"))
        viewModel.onAction(CreateCircleUiAction.DescriptionChanged("X".repeat(251)))

        viewModel.onAction(CreateCircleUiAction.CreateClicked)
        testDispatcher.scheduler.advanceUntilIdle()

        // The field stops at 250, as New entry's do, so the "too long" error can no longer arise.
        assertThat(viewModel.uiState.value.descriptionError).isNull()
        coVerify(exactly = 1) { createCircleUseCase(any(), any(), "X".repeat(250)) }
    }

    @Test
    fun currencySheet_opensAndCloses() = runTest {
        viewModel.onAction(CreateCircleUiAction.OpenCurrencySheet)
        assertThat(viewModel.uiState.value.showCurrencySheet).isTrue()
        viewModel.onAction(CreateCircleUiAction.DismissCurrencySheet)
        assertThat(viewModel.uiState.value.showCurrencySheet).isFalse()
    }

    @Test
    fun create_shortName_showsNameError_andWritesNothing() = runTest {
        viewModel.onAction(CreateCircleUiAction.NameChanged("  "))
        viewModel.onAction(CreateCircleUiAction.CreateClicked)

        assertThat(viewModel.uiState.value.nameError).isEqualTo(
            UiText.StringResource(R.string.new_circle_error_name)
        )
        coVerify(exactly = 0) { createCircleUseCase(any(), any(), any()) }
    }

    @Test
    fun createClicked_success_setsActiveCircleAndNavigatesToDashboard() = runTest {
        coEvery {
            createCircleUseCase("Syndicate One", Currency.BDT, null)
        } returns Result.success("fund-uuid-999")
        coEvery { setActiveCircleUseCase("fund-uuid-999") } returns Result.success(Unit)

        viewModel.onAction(CreateCircleUiAction.NameChanged("Syndicate One"))

        viewModel.uiEffect.test {
            viewModel.onAction(CreateCircleUiAction.CreateClicked)

            testDispatcher.scheduler.advanceUntilIdle()

            val effect = awaitItem()
            assertThat(effect).isEqualTo(CreateCircleUiEffect.NavigateToDashboard("fund-uuid-999"))
            coVerify(exactly = 1) { setActiveCircleUseCase("fund-uuid-999") }
            assertThat(viewModel.uiState.value.isLoading).isFalse()
        }
    }

    @Test
    fun failure_limit_saysUpToFiveCircles() = runTest {
        coEvery { createCircleUseCase("Syndicate Six", Currency.EUR, null) } returns
            Result.failure(FundCircleError.Business.CircleLimitReached)
        viewModel.onAction(CreateCircleUiAction.NameChanged("Syndicate Six"))
        viewModel.onAction(CreateCircleUiAction.CurrencySelected(Currency.EUR))

        viewModel.onAction(CreateCircleUiAction.CreateClicked)
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.isLoading).isFalse()
        assertThat(viewModel.uiState.value.generalError).isEqualTo(UiText.StringResource(R.string.circle_error_limit_reached))
    }

    @Test
    fun failure_unknown_neverShowsRawMessage() = runTest {
        coEvery { createCircleUseCase(any(), any(), any()) } returns Result.failure(RuntimeException("PERMISSION_DENIED"))
        viewModel.onAction(CreateCircleUiAction.NameChanged("Land fund"))

        viewModel.onAction(CreateCircleUiAction.CreateClicked)
        testDispatcher.scheduler.advanceUntilIdle()

        assertThat(viewModel.uiState.value.generalError).isEqualTo(UiText.StringResource(R.string.new_circle_error_create))
    }

    @Test
    fun backClicked_emitsNavigateBackEffect() = runTest {
        viewModel.uiEffect.test {
            viewModel.onAction(CreateCircleUiAction.BackClicked)

            val effect = awaitItem()
            assertThat(effect).isEqualTo(CreateCircleUiEffect.NavigateBack)
        }
    }

    @Test
    fun typingPastTheLimit_keepsTheFirst50And250Characters() = runTest {
        viewModel.onAction(CreateCircleUiAction.NameChanged("x".repeat(60)))
        viewModel.onAction(CreateCircleUiAction.DescriptionChanged("y".repeat(300)))

        // Like New entry: the counter reaches "0 left" and stops there, instead of vanishing.
        assertThat(viewModel.uiState.value.name.length).isEqualTo(CreateCircleViewModel.MAX_NAME)
        assertThat(viewModel.uiState.value.description.length).isEqualTo(CreateCircleViewModel.MAX_DESCRIPTION)
    }

    @Test
    fun typingIntoAFullField_isRefused_andKeepsItsLastCharacter() = runTest {
        val fullName = "a".repeat(CreateCircleViewModel.MAX_NAME - 1) + "z"
        val fullDescription = "b".repeat(CreateCircleViewModel.MAX_DESCRIPTION - 1) + "z"
        viewModel.onAction(CreateCircleUiAction.NameChanged(fullName))
        viewModel.onAction(CreateCircleUiAction.DescriptionChanged(fullDescription))

        viewModel.onAction(CreateCircleUiAction.NameChanged("X$fullName"))
        viewModel.onAction(CreateCircleUiAction.DescriptionChanged("X$fullDescription"))

        assertThat(viewModel.uiState.value.name).isEqualTo(fullName)
        assertThat(viewModel.uiState.value.description).isEqualTo(fullDescription)
    }
}
