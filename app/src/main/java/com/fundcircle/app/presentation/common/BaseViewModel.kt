package com.fundcircle.app.presentation.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fundcircle.app.core.network.NetworkMonitor
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Base ViewModel implementing Unidirectional Data Flow (MVI).
 */
abstract class BaseViewModel<State : UiState, Action : UiAction, Effect : UiEffect>(
    initialState: State
) : ViewModel() {

    private val _uiState = MutableStateFlow(initialState)
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    private val _uiEffect = Channel<Effect>(Channel.BUFFERED)
    val uiEffect = _uiEffect.receiveAsFlow()

    abstract fun onAction(action: Action)

    /**
     * Atomic: two updates racing from different coroutines can't drop one another. The reducer may
     * run more than once under contention, so keep it a pure copy(...).
     */
    protected fun setState(reducer: State.() -> State) {
        _uiState.update { it.reducer() }
    }

    /**
     * Keeps the screen's offline flag in step with [networkMonitor] (Invariant 5). Call it once,
     * from `init`: `observeConnectivity(networkMonitor) { offline -> copy(isOffline = offline) }`.
     */
    protected fun observeConnectivity(networkMonitor: NetworkMonitor, withOffline: State.(Boolean) -> State) {
        networkMonitor.isOnline
            .onEach { online -> setState { withOffline(!online) } }
            .launchIn(viewModelScope)
    }

    protected fun sendEffect(effect: Effect) {
        viewModelScope.launch {
            _uiEffect.send(effect)
        }
    }
}
