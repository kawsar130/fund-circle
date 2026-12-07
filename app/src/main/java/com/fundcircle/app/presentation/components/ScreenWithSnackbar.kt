package com.fundcircle.app.presentation.components

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fundcircle.app.core.common.UiText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * A screen's short messages (snackbars). Make one with [rememberScreenMessages] and hand it to
 * [ScreenWithSnackbar], which shows them.
 */
@Stable
class ScreenMessages internal constructor(
    internal val hostState: SnackbarHostState,
    private val scope: CoroutineScope,
    private val context: Context
) {
    /**
     * Shows [message] and returns at once. Effect handlers use this, so a Back or navigation effect
     * behind the message runs on time. With an [action] (such as "Try again") the message stays
     * longer, and [onAction] runs if the person taps it.
     */
    fun show(message: UiText, action: UiText? = null, onAction: () -> Unit = {}) {
        scope.launch {
            val result = hostState.showSnackbar(
                message = message.asString(context),
                actionLabel = action?.asString(context),
                duration = if (action != null) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) onAction()
        }
    }

    /**
     * Shows [message] and returns once it has gone. Use it only from a `LaunchedEffect` keyed on a
     * message held in state, which is cleared afterwards. Never use it from an effect handler.
     */
    suspend fun showAndWait(message: UiText) {
        hostState.showSnackbar(message.asString(context))
    }
}

@Composable
fun rememberScreenMessages(): ScreenMessages {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    return remember(scope, context) { ScreenMessages(SnackbarHostState(), scope, context) }
}

/**
 * The frame of every screen that shows messages: the content fills the screen, and [messages] show
 * at the bottom, above the navigation bar. [lift] raises them further, above a floating button.
 */
@Composable
fun ScreenWithSnackbar(
    messages: ScreenMessages,
    modifier: Modifier = Modifier,
    lift: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier.fillMaxSize()) {
        content()
        SnackbarHost(
            hostState = messages.hostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = lift)
        )
    }
}
