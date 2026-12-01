package com.fundcircle.app.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText

/**
 * Says that a change the app had shown as saved was refused once the phone reconnected, over
 * whatever screen is open. It stays until the person taps OK, then the next one shows.
 */
@Composable
fun WriteRejectionNotice(notice: UiText?, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val hostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val ok = stringResource(R.string.write_rejected_ok)
    val dismiss by rememberUpdatedState(onDismiss)

    LaunchedEffect(notice) {
        val message = notice?.asString(context) ?: return@LaunchedEffect
        val result = hostState.showSnackbar(message, actionLabel = ok, duration = SnackbarDuration.Indefinite)
        if (result == SnackbarResult.ActionPerformed || result == SnackbarResult.Dismissed) dismiss()
    }

    Box(modifier.fillMaxSize()) {
        SnackbarHost(
            hostState = hostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
        )
    }
}
