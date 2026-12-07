package com.fundcircle.app.presentation.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.flow.Flow

/**
 * The one way a route composable carries out its ViewModel's effects:
 * `CollectEffects(viewModel.uiEffect) { effect -> when (effect) { … } }`.
 *
 * Effects are taken only while the screen is started. One sent while the app is in the background
 * waits in the ViewModel's channel until the person comes back. That matters for anything that must
 * happen in front of them, such as Android refusing to restart the app from the background after an
 * account is deleted.
 *
 * [onEffect] is not a suspend function, so it can't wait. A message goes through
 * [com.fundcircle.app.presentation.components.ScreenMessages.show], which launches it, so a Back or
 * navigation effect queued behind a message is never held up.
 */
@Composable
fun <E : UiEffect> CollectEffects(effects: Flow<E>, onEffect: (E) -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnEffect by rememberUpdatedState(onEffect)
    LaunchedEffect(effects, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            effects.collect { currentOnEffect(it) }
        }
    }
}
