package com.fundcircle.app.presentation.components

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.presentation.common.CollectEffects
import com.fundcircle.app.presentation.common.UiEffect
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The shared effect and message plumbing every route uses: CollectEffects with ScreenMessages and
 * ScreenWithSnackbar. A message never holds up the effects behind it, and effects wait while the
 * screen is stopped.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenWithSnackbarTest {

    @get:Rule
    val rule = createComposeRule()

    private sealed interface Effect : UiEffect {
        data class Message(val text: UiText, val retry: Boolean = false) : Effect
        data object Back : Effect
    }

    private val effects = Channel<Effect>(Channel.BUFFERED)
    private val lifecycle = TestLifecycle()
    private lateinit var messages: ScreenMessages
    private var wentBack = 0
    private var retries = 0

    private val failed = Effect.Message(UiText.StringResource(R.string.entry_error_loading), retry = true)
    private val retryLabel get() = ApplicationProvider.getApplicationContext<Context>().getString(R.string.common_try_again)

    private fun show() {
        rule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides lifecycle) {
                FundCircleTheme(darkTheme = false) {
                    messages = rememberScreenMessages()
                    CollectEffects(effects.receiveAsFlow()) { effect ->
                        when (effect) {
                            is Effect.Message -> messages.show(
                                message = effect.text,
                                action = if (effect.retry) UiText.StringResource(R.string.common_try_again) else null,
                                onAction = { retries++ }
                            )
                            Effect.Back -> wentBack++
                        }
                    }
                    ScreenWithSnackbar(messages) { Text("content") }
                }
            }
        }
    }

    @Test
    fun aMessage_doesNotHoldUpGoingBack() {
        show()
        effects.trySend(failed)
        rule.waitForIdle()

        effects.trySend(Effect.Back)
        rule.waitForIdle()

        assertThat(wentBack).isEqualTo(1)
    }

    @Test
    fun aMessageWithTryAgain_staysLongerButClosesOnItsOwn() {
        show()
        effects.trySend(failed)
        rule.waitForIdle()

        assertThat(messages.hostState.currentSnackbarData?.visuals?.duration).isEqualTo(SnackbarDuration.Long)
    }

    @Test
    fun aPlainMessage_isShort() {
        show()
        effects.trySend(Effect.Message(UiText.StringResource(R.string.entry_error_loading)))
        rule.waitForIdle()

        assertThat(messages.hostState.currentSnackbarData?.visuals?.duration).isEqualTo(SnackbarDuration.Short)
        assertThat(messages.hostState.currentSnackbarData?.visuals?.actionLabel).isNull()
    }

    @Test
    fun tryAgain_runsTheAction() {
        show()
        effects.trySend(failed)
        rule.waitForIdle()

        rule.onNodeWithText(retryLabel).performClick()
        rule.waitForIdle()

        assertThat(retries).isEqualTo(1)
    }

    @Test
    fun effects_waitWhileTheScreenIsStopped() {
        show()
        rule.runOnUiThread { lifecycle.registry.currentState = Lifecycle.State.CREATED }
        rule.waitForIdle()

        effects.trySend(Effect.Back)
        rule.waitForIdle()
        assertThat(wentBack).isEqualTo(0)

        rule.runOnUiThread { lifecycle.registry.currentState = Lifecycle.State.RESUMED }
        rule.waitForIdle()
        assertThat(wentBack).isEqualTo(1)
    }

    private class TestLifecycle : LifecycleOwner {
        val registry = LifecycleRegistry.createUnsafe(this).apply { currentState = Lifecycle.State.RESUMED }
        override val lifecycle: Lifecycle get() = registry
    }
}
