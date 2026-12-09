package com.fundcircle.app.presentation.common

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.insert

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

/**
 * Shows a digit string with thousands separators ("1234567" as "1,234,567") while typing. The commas
 * are only drawn: the field's text stays plain digits, and the cursor steps over them.
 */
object GroupedDigitsTransformation : OutputTransformation {

    override fun TextFieldBuffer.transformOutput() {
        commaPositions(length).forEach { insert(it, ",") }
    }

    /** [digits] as the field shows them, for measuring. */
    fun grouped(digits: String): String =
        StringBuilder(digits).apply { commaPositions(length).forEach { insert(it, ',') } }.toString()

    /** A comma goes before every digit that has a positive multiple of 3 after it; rightmost first, so each insert leaves the rest in place. */
    private fun commaPositions(length: Int): IntProgression = (length - 3) downTo 1 step 3
}
