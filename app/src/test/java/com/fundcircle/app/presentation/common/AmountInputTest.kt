package com.fundcircle.app.presentation.common

import androidx.compose.ui.text.AnnotatedString
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AmountInputTest {

    @Test
    fun sanitize_keepsDigitsOnly() {
        assertThat(AmountInput.sanitize("5,000")).isEqualTo("5000")
        assertThat(AmountInput.sanitize("৳5000")).isEqualTo("5000")
    }

    @Test
    fun sanitize_dropsAPastedFractionInsteadOfMultiplyingIt() {
        assertThat(AmountInput.sanitize("5,000.00")).isEqualTo("5000")
        assertThat(AmountInput.sanitize("৳5000.5")).isEqualTo("5000")
        assertThat(AmountInput.sanitize("5 000,50")).isEqualTo("5000")
    }

    @Test
    fun sanitize_keepsThreeDigitGroupsAfterADotAsGrouping() {
        assertThat(AmountInput.sanitize("€5.000")).isEqualTo("5000")
        assertThat(AmountInput.sanitize("1.234.567")).isEqualTo("1234567")
    }

    @Test
    fun accept_refusesAKeystrokeThatWouldPassTwelveDigits() {
        val full = "999999999999"
        assertThat(AmountInput.accept(previous = full, raw = "1999999999999")).isEqualTo(full)
        assertThat(AmountInput.accept(previous = full, raw = "9999999999990")).isEqualTo(full)
    }

    @Test
    fun accept_cleansOrdinaryInput() {
        assertThat(AmountInput.accept(previous = "", raw = "৳5,000")).isEqualTo("5000")
        assertThat(AmountInput.accept(previous = "500", raw = "5000")).isEqualTo("5000")
        assertThat(AmountInput.accept(previous = "5000", raw = "500")).isEqualTo("500")
    }

    @Test
    fun sanitize_dropsLeadingZeros() {
        assertThat(AmountInput.sanitize("0005")).isEqualTo("5")
        assertThat(AmountInput.sanitize("0")).isEqualTo("")
    }

    @Test
    fun sanitize_capsAtTwelveDigits() {
        assertThat(AmountInput.MAX_DIGITS).isEqualTo(12)
        assertThat(AmountInput.sanitize("1234567890123456")).isEqualTo("123456789012")
    }

    @Test
    fun toAmount_readsDigits_orNullWhenEmpty() {
        assertThat(AmountInput.toAmount("")).isNull()
        assertThat(AmountInput.toAmount("5000")).isEqualTo(5000L)
        assertThat(AmountInput.toAmount("999999999999")).isEqualTo(999_999_999_999L)
    }

    @Test
    fun groupedDigits_insertsCommas_andMapsCursorPositions() {
        val result = GroupedDigitsTransformation().filter(AnnotatedString("1234567"))
        assertThat(result.text.text).isEqualTo("1,234,567")
        with(result.offsetMapping) {
            assertThat(originalToTransformed(0)).isEqualTo(0)
            assertThat(originalToTransformed(1)).isEqualTo(1)
            assertThat(originalToTransformed(4)).isEqualTo(5)
            assertThat(originalToTransformed(7)).isEqualTo(9)
            assertThat(transformedToOriginal(5)).isEqualTo(4)
            assertThat(transformedToOriginal(2)).isEqualTo(1)
            assertThat(transformedToOriginal(9)).isEqualTo(7)
        }
    }

    @Test
    fun groupedDigits_leavesShortAndEmptyInputAlone() {
        assertThat(GroupedDigitsTransformation().filter(AnnotatedString("500")).text.text).isEqualTo("500")
        assertThat(GroupedDigitsTransformation().filter(AnnotatedString("")).text.text).isEqualTo("")
    }
}
