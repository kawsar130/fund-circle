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
}
