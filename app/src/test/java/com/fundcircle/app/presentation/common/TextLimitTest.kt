package com.fundcircle.app.presentation.common

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TextLimitTest {

    @Test
    fun underTheLimit_keepsTheEdit() {
        assertThat(limitedEdit("ab", "abc", 5)).isEqualTo("abc")
    }

    @Test
    fun typingIntoAFullField_isRefused() {
        assertThat(limitedEdit("abcde", "abXcde", 5)).isEqualTo("abcde")
    }

    @Test
    fun aPasteOverTheLimit_keepsTheFirstMax() {
        assertThat(limitedEdit("ab", "ab" + "x".repeat(10), 5)).isEqualTo("abxxx")
    }

    @Test
    fun aCutNeverSplitsAnEmoji() {
        assertThat(limitedEdit("", "abcd😀", 5)).isEqualTo("abcd")
    }

    @Test
    fun deletingInAFullField_isKept() {
        assertThat(limitedEdit("abcde", "abde", 5)).isEqualTo("abde")
    }

    @Test
    fun replacingACharacterInAFullField_isKept() {
        assertThat(limitedEdit("abcde", "abXde", 5)).isEqualTo("abXde")
    }

    @Test
    fun anEmojiThatFitsExactly_isKept() {
        assertThat(limitedEdit("abc", "abc😀x", 5)).isEqualTo("abc😀")
    }

    @Test
    fun aPasteInTheMiddle_trimsWhatWasPasted_neverTheTextAfterIt() {
        assertThat(limitedEdit("abcd", "abXYZcd", 5)).isEqualTo("abXcd")
    }

    @Test
    fun replacingASelectionWithALongerPaste_keepsTheTextAroundIt() {
        // "bc" selected and replaced with "WXYZ".
        assertThat(limitedEdit("abcd", "aWXYZd", 5)).isEqualTo("aWXYd")
    }

    @Test
    fun aPasteInTheMiddle_neverSplitsAnEmoji() {
        assertThat(limitedEdit("abcd", "ab😀cd", 5)).isEqualTo("abcd")
    }

    @Test
    fun aPasteNextToAnEmoji_keepsTheEmojiWhole() {
        assertThat(limitedEdit("a😀", "a😀xyz", 5)).isEqualTo("a😀xy")
    }

    @Test
    fun aRefusedKeystroke_keepsTheCursorWhereItWas() {
        val full = TextFieldValue("abcde", TextRange(2))
        val typed = TextFieldValue("abXcde", TextRange(3))

        assertThat(limitedEdit(full, typed, 5)).isEqualTo(full)
    }

    @Test
    fun aCutPaste_putsTheCursorAfterWhatWasKept() {
        val before = TextFieldValue("abcd", TextRange(2))
        val pasted = TextFieldValue("abXYZcd", TextRange(5))

        assertThat(limitedEdit(before, pasted, 5)).isEqualTo(TextFieldValue("abXcd", TextRange(3)))
    }

    @Test
    fun anEditThatFits_keepsTheFieldsOwnCursor() {
        val typed = TextFieldValue("abc", TextRange(1))

        assertThat(limitedEdit(TextFieldValue("ac", TextRange(1)), typed, 5)).isEqualTo(typed)
    }
}
