package com.fundcircle.app.presentation.common

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * Typed or pasted amounts are kept as whole-unit digits (Invariant 1). Anything that is not a digit
 * is dropped ("৳5,000" becomes "5000"), leading zeros go, and the value is capped at [MAX_DIGITS].
 */
object AmountInput {

    /** 999,999,999,999 at most: well inside Long, and still fits one line at the smallest size. */
    const val MAX_DIGITS = 12

    fun sanitize(raw: String): String = raw.filter { it in '0'..'9' }.trimStart('0').take(MAX_DIGITS)

    fun toAmount(digits: String): Long? = digits.takeIf { it.isNotEmpty() }?.toLong()
}

/** Shows a digit string with thousands separators ("1234567" as "1,234,567") while typing. */
class GroupedDigitsTransformation : VisualTransformation {

    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        val grouped = buildString {
            digits.forEachIndexed { index, char ->
                if (index > 0 && (digits.length - index) % 3 == 0) append(',')
                append(char)
            }
        }
        return TransformedText(AnnotatedString(grouped), GroupedOffsetMapping(digits.length))
    }

    /** A comma sits before every position whose remaining digit count is a positive multiple of 3. */
    private class GroupedOffsetMapping(private val length: Int) : OffsetMapping {

        private fun commasBefore(offset: Int): Int =
            (1 until offset).count { index -> (length - index) % 3 == 0 }

        override fun originalToTransformed(offset: Int): Int = offset + commasBefore(offset)

        override fun transformedToOriginal(offset: Int): Int {
            var original = 0
            while (original < length && originalToTransformed(original + 1) <= offset) original++
            return original
        }
    }
}
