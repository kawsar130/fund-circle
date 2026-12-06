package com.fundcircle.app.presentation.screens.account

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.repository.LocalDataEraser
import com.fundcircle.app.domain.usecase.DeleteAccountUseCase
import com.fundcircle.app.domain.usecase.LoadDeletionPlanUseCase
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.fundcircle.app.data.datasource.remote.GoogleAuthClient
import com.fundcircle.app.data.datasource.remote.GoogleSignInResult
import kotlinx.coroutines.awaitCancellation
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The finished deletion restarts the app only while the screen is visible, when Android allows it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class DeleteAccountRouteTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    @Test
    fun aDeletionFinishedInTheBackground_restartsOnlyOnceTheScreenIsBack() {
        val load: LoadDeletionPlanUseCase = mockk { coEvery { this@mockk.invoke() } returns Result.success(emptyList()) }
        val delete: DeleteAccountUseCase = mockk { coEvery { this@mockk.invoke(any(), any()) } returns Result.success(Unit) }
        val network: NetworkMonitor = mockk { every { isOnline } returns MutableStateFlow(true) }
        val viewModel = DeleteAccountViewModel(load, delete, mockk<LocalDataEraser>(relaxed = true), network)
        val owner = Owner()
        var restarted = 0
        rule.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED }
        rule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                FundCircleTheme(darkTheme = false) {
                    DeleteAccountRoute(onNavigateBack = {}, onAccountDeleted = { restarted++ }, viewModel = viewModel)
                }
            }
        }
        rule.waitForIdle()

        rule.runOnIdle { owner.registry.currentState = Lifecycle.State.CREATED } // The person switched apps.
        rule.runOnIdle { viewModel.onAction(DeleteAccountUiAction.SignedIn("token")) }
        rule.waitForIdle()
        assertThat(restarted).isEqualTo(0)

        rule.runOnIdle { owner.registry.currentState = Lifecycle.State.RESUMED } // They came back.
        rule.waitForIdle()
        assertThat(restarted).isEqualTo(1)
    }

    private fun viewModel(): DeleteAccountViewModel {
        val load: LoadDeletionPlanUseCase = mockk { coEvery { this@mockk.invoke() } returns Result.success(emptyList()) }
        val delete: DeleteAccountUseCase = mockk { coEvery { this@mockk.invoke(any(), any()) } returns Result.failure(RuntimeException("x")) }
        val network: NetworkMonitor = mockk { every { isOnline } returns MutableStateFlow(true) }
        return DeleteAccountViewModel(load, delete, mockk<LocalDataEraser>(relaxed = true), network)
    }

    // Rotating while Google's prompt was open dropped the request: nothing happened and the person
    // had to start again. A screen made afresh while still waiting asks Google again.
    @Test
    fun aScreenMadeAfreshWhileWaitingForGoogle_asksAgain() {
        val viewModel = viewModel()
        var asked = 0
        val authClient: GoogleAuthClient = mockk {
            coEvery { getGoogleIdToken(any()) } coAnswers {
                asked++
                if (asked == 1) awaitCancellation() else GoogleSignInResult.Cancelled
            }
        }
        var shown by mutableStateOf(true)
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                if (shown) DeleteAccountRoute(onNavigateBack = {}, onAccountDeleted = {}, viewModel = viewModel, googleAuthClient = authClient)
            }
        }
        rule.runOnIdle { viewModel.onAction(DeleteAccountUiAction.ConfirmClicked) }
        rule.waitForIdle()
        assertThat(asked).isEqualTo(1)

        rule.runOnIdle { shown = false } // The activity is made again, as on rotation.
        rule.waitForIdle()
        rule.runOnIdle { shown = true }
        rule.waitForIdle()

        assertThat(asked).isEqualTo(2)
        assertThat(viewModel.uiState.value.awaitingSignIn).isFalse()
    }

    @Test
    fun confirmingTwice_opensGooglesPromptOnce() {
        val viewModel = viewModel()
        var asked = 0
        val authClient: GoogleAuthClient = mockk {
            coEvery { getGoogleIdToken(any()) } coAnswers { asked++; awaitCancellation() }
        }
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                DeleteAccountRoute(onNavigateBack = {}, onAccountDeleted = {}, viewModel = viewModel, googleAuthClient = authClient)
            }
        }
        rule.runOnIdle {
            viewModel.onAction(DeleteAccountUiAction.ConfirmClicked)
            viewModel.onAction(DeleteAccountUiAction.ConfirmClicked)
        }
        rule.waitForIdle()

        assertThat(asked).isEqualTo(1)
    }
}
