package com.fundcircle.app.presentation.common

import java.text.BreakIterator

/**
 * The one rule for a text field with a [max] length:
 * - An edit that fits is kept as typed, deletions and replacements included.
 * - A keystroke into a field already at [max] is refused, so typing in the middle never drops
 *   the field's last character.
 * - A paste that goes past [max] keeps as much of what was pasted as fits, cut at a character
 *   boundary so an emoji is never split. The text around it, which the person kept, stays whole.
 */
fun limitedEdit(previous: String, proposed: String, max: Int): String {
    if (proposed.length <= max) return proposed
    if (previous.length >= max) return previous

    // What stayed the same on either side of the edit; the middle of [proposed] is what was added.
    var prefix = proposed.commonPrefixWith(previous).length
    if (prefix > 0 && proposed[prefix - 1].isHighSurrogate()) prefix--
    var suffix = proposed.commonSuffixWith(previous).length.coerceAtMost(minOf(proposed.length, previous.length) - prefix)
    if (suffix > 0 && proposed[proposed.length - suffix].isLowSurrogate()) suffix--

    val added = proposed.substring(prefix, proposed.length - suffix)
    val room = (max - prefix - suffix).coerceAtLeast(0)
    return proposed.take(prefix) + added.cutAt(room) + proposed.takeLast(suffix)
}

/** The first [length] characters, or fewer so a character (an emoji, say) is never split. */
private fun String.cutAt(length: Int): String {
    if (length >= this.length) return this
    val characters = BreakIterator.getCharacterInstance().apply { setText(this@cutAt) }
    val end = if (characters.isBoundary(length)) length else characters.preceding(length)
    return take(end.coerceAtLeast(0))
}
