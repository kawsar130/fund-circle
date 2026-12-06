package com.fundcircle.app.presentation.screens.auth

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.data.datasource.remote.GoogleAuthClient
import com.fundcircle.app.data.datasource.remote.GoogleSignInResult
import com.fundcircle.app.domain.usecase.GetActiveCircleUseCase
import com.fundcircle.app.domain.usecase.ObserveAuthStateUseCase
import com.fundcircle.app.domain.usecase.SignInWithGoogleUseCase
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * B5: rotating the phone while Google's account picker was open dropped the request (it was a
 * one-off effect), leaving "Signing in…" on screen until the person pressed Back.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AuthRouteTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun aScreenMadeAfreshWhileWaitingForGoogle_asksAgain() {
        val observeAuth: ObserveAuthStateUseCase = mockk { every { this@mockk.invoke() } returns flowOf(null) }
        val network: NetworkMonitor = mockk { every { isOnline } returns MutableStateFlow(true) }
        val viewModel = AuthViewModel(
            mockk<SignInWithGoogleUseCase>(relaxed = true), observeAuth, mockk<GetActiveCircleUseCase>(relaxed = true), network
        )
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
                if (shown) AuthScreen(onNavigateToHub = {}, onNavigateToDashboard = {}, viewModel = viewModel, googleAuthClient = authClient)
            }
        }
        rule.runOnIdle { viewModel.onAction(AuthUiAction.SignInClicked) }
        rule.waitForIdle()
        assertThat(asked).isEqualTo(1)

        rule.runOnIdle { shown = false } // The activity is made again, as on rotation.
        rule.waitForIdle()
        rule.runOnIdle { shown = true }
        rule.waitForIdle()

        assertThat(asked).isEqualTo(2)
        assertThat(viewModel.uiState.value.isLoading).isFalse()
    }
}
