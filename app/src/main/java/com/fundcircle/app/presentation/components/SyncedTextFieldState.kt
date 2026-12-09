package com.fundcircle.app.presentation.components

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow

/**
 * The [TextFieldState] of a field whose text lives in a ViewModel's UiState, which stays the one record.
 * - Each edit the person makes goes out through [onTextChange], once the edit is applied (by the next
 *   frame). The field's input transformation applies the ViewModel's own typing rule first, so the
 *   ViewModel keeps the text as sent.
 * - When the ViewModel sets [text] to something the field didn't send (a reset, saved details arriving),
 *   the field takes it, cursor at the end, and that change is not sent back.
 * - The ViewModel's copy can trail a fast typist by a frame. An older edit coming back is recognised as
 *   one, so it never overwrites what was typed since.
 */
@Composable
internal fun rememberSyncedTextFieldState(text: String, onTextChange: (String) -> Unit): TextFieldState {
    // Not saved: as before, the ViewModel's text is what a recreated screen shows.
    val state = remember { TextFieldState(text) }
    val sync = remember { TextSync(setByViewModel = text) }
    val currentOnTextChange by rememberUpdatedState(onTextChange)

    LaunchedEffect(text) {
        if (sync.isEcho(text)) return@LaunchedEffect
        if (text != state.text.toString()) {
            sync.setByViewModel = text
            state.setTextAndPlaceCursorAtEnd(text)
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { current ->
            val fromViewModel = current == sync.setByViewModel
            sync.setByViewModel = null
            if (!fromViewModel) {
                sync.sent(current)
                currentOnTextChange(current)
            }
        }
    }
    return state
}

/** What passed between the field and the ViewModel. Used on the main thread only. */
private class TextSync(var setByViewModel: String?) {

    /** Text the field sent that the ViewModel hasn't handed back yet, oldest first. */
    private val unconfirmed = ArrayDeque<String>()

    fun sent(text: String) = unconfirmed.addLast(text)

    /** True when [text] from the ViewModel is an edit the field sent; that one and any older are settled. */
    fun isEcho(text: String): Boolean {
        val index = unconfirmed.indexOf(text)
        repeat(if (index >= 0) index + 1 else unconfirmed.size) { unconfirmed.removeFirst() }
        return index >= 0
    }
}
