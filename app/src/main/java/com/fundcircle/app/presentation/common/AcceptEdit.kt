package com.fundcircle.app.presentation.common

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.text.TextRange

/**
 * A field's typing rule as an [InputTransformation]. [accept] gets the text before and after an edit
 * and returns the text to keep:
 * - the edit as made, which stands, cursor and all;
 * - the text before it, which refuses the edit and leaves the field, cursor included, as it was;
 * - anything else (a paste cut to fit, say), which the field shows with the cursor still before the
 *   text that followed it.
 */
class AcceptEdit(private val accept: (previous: String, proposed: String) -> String) : InputTransformation {

    override fun TextFieldBuffer.transformInput() {
        val previous = originalText.toString()
        val proposed = asCharSequence().toString()
        when (val kept = accept(previous, proposed)) {
            proposed -> Unit
            previous -> revertAllChanges()
            else -> {
                val afterCursor = proposed.length - selection.end
                replace(0, length, kept)
                selection = TextRange((kept.length - afterCursor).coerceIn(0, kept.length))
            }
        }
    }
}
