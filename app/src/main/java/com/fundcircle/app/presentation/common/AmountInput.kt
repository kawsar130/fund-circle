package com.fundcircle.app.presentation.common

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

/**
 * Typed or pasted amounts are kept as whole-unit digits (Invariant 1). A pasted fraction such as
 * ".00" or ",50" is dropped rather than read as more digits; anything else that is not a digit goes
 * ("৳5,000" becomes "5000"), as do leading zeros. Three digits after a dot are grouping ("€5.000").
 */
object AmountInput {

    /** 999,999,999,999 at most: well inside Long, and still fits one line at the smallest size. */
    const val MAX_DIGITS = 12

    /** One or two digits after a final dot or comma: cents or poisha, which whole amounts never have. */
    private val TrailingFraction = Regex("""[.,]\d{1,2}\s*$""")

    private fun digitsOf(raw: String): String =
        raw.replace(TrailingFraction, "").filter { it in '0'..'9' }.trimStart('0')

    fun sanitize(raw: String): String = digitsOf(raw).take(MAX_DIGITS)

    /**
     * The field's new digits after an edit: [raw] cleaned, or [previous] unchanged when the edit
     * would pass [MAX_DIGITS]. Refusing the edit keeps a full amount from changing under the cursor.
     */
    fun accept(previous: String, raw: String): String {
        val digits = digitsOf(raw)
        return if (digits.length > MAX_DIGITS) previous else digits
    }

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
