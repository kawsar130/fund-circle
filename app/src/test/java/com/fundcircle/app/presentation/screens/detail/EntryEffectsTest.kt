package com.fundcircle.app.presentation.screens.detail

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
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

/** Entry's effects: the Try again snackbar closes on its own and never holds up the back arrow. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class EntryEffectsTest {

    @get:Rule
    val rule = createComposeRule()

    private val effects = Channel<TransactionDetailUiEffect>(Channel.BUFFERED)
    private val host = SnackbarHostState()
    private var wentBack = false
    private var retries = 0

    private val failed = TransactionDetailUiEffect.ShowSnackbar(UiText.StringResource(R.string.entry_error_loading), retry = true)

    private fun show() {
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                Box {
                    EntryEffects(effects.receiveAsFlow(), host, onNavigateBack = { wentBack = true }, onRetry = { retries++ })
                    SnackbarHost(host)
                }
            }
        }
    }

    @Test
    fun theTryAgainSnackbar_doesNotHoldUpGoingBack() {
        show()
        effects.trySend(failed)
        rule.waitForIdle()

        effects.trySend(TransactionDetailUiEffect.NavigateBack)
        rule.waitForIdle()

        assertThat(wentBack).isTrue()
    }

    @Test
    fun theTryAgainSnackbar_closesOnItsOwn() {
        show()
        effects.trySend(failed)
        rule.waitForIdle()

        assertThat(host.currentSnackbarData?.visuals?.duration).isEqualTo(SnackbarDuration.Long)
    }

    @Test
    fun tryAgain_retries() {
        show()
        effects.trySend(failed)
        rule.waitForIdle()

        rule.onNodeWithText(ApplicationProvider.getApplicationContext<Context>().getString(R.string.home_retry)).performClick()
        rule.waitForIdle()

        assertThat(retries).isEqualTo(1)
    }
}
