package com.fundcircle.app.presentation.common

import java.text.BreakIterator

/**
 * The one rule for a text field with a [max] length:
 * - An edit that fits is kept as typed, deletions and replacements included.
 * - A keystroke into a field already at [max] is refused, so typing in the middle never drops
 *   the field's last character.
 * - A paste that goes past [max] keeps its first characters, cut at a character boundary so an
 *   emoji is never split in half.
 */
fun limitedEdit(previous: String, proposed: String, max: Int): String {
    if (proposed.length <= max) return proposed
    if (previous.length >= max) return previous
    val characters = BreakIterator.getCharacterInstance().apply { setText(proposed) }
    val end = if (characters.isBoundary(max)) max else characters.preceding(max)
    return proposed.take(end.coerceAtLeast(0))
}
