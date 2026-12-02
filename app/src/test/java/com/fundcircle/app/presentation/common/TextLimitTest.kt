package com.fundcircle.app.presentation.common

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
}
