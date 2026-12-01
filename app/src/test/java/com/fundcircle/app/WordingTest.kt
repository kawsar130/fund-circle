package com.fundcircle.app

import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * Keeps the old wording out of the app (spec 7): no emoji or decorative symbols, none of the
 * engineer words the redesign removed, and no all-caps labels. Reads strings.xml directly.
 */
class WordingTest {

    private val strings: Map<String, String> by lazy {
        val file = listOf("src/main/res/values/strings.xml", "app/src/main/res/values/strings.xml").map(::File).first { it.exists() }
        Regex("""<string name="([^"]+)"[^>]*>(.*?)</string>""", RegexOption.DOT_MATCHES_ALL)
            .findAll(file.readText())
            .associate { it.groupValues[1] to it.groupValues[2] }
            .plus(
                Regex("""<plurals name="([^"]+)">(.*?)</plurals>""", RegexOption.DOT_MATCHES_ALL)
                    .findAll(file.readText()).associate { it.groupValues[1] to it.groupValues[2] }
            )
    }

    private fun failing(check: (String, String) -> Boolean): List<String> =
        strings.filter { (name, value) -> check(name, value) }.map { (name, value) -> "$name = $value" }

    @Test
    fun noEmojiOrDecorativeSymbols() {
        fun decorative(cp: Int) = cp in 0x2190..0x21FF || cp in 0x2600..0x27BF || cp in 0x1F000..0x1FAFF || cp == 0xFE0F
        val bad = failing { _, value -> value.codePoints().anyMatch(::decorative) }
        assertWithMessage("Strings with emoji or decorative symbols").that(bad).isEmpty()
    }

    @Test
    fun noRetiredWords() {
        val retired = Regex("""\b(stakeholders?|ledgers?|transactions?|kyc|governance)\b""", RegexOption.IGNORE_CASE)
        // "Bank & transaction charges" names a kind of expense in the bank's own words.
        val allowed = setOf("expense_category_bank_and_transaction_charges")
        val bad = failing { name, value ->
            name !in allowed && (retired.containsMatchIn(value) || (name != "app_name" && value.contains("Fund Circle")))
        }
        assertWithMessage("Strings with words the redesign retired").that(bad).isEmpty()
    }

    @Test
    fun noAllCapsLabels() {
        val placeholders = Regex("""%\d+\$[sd]|%[sd]""")
        val bad = failing { _, value -> Regex("""\b[A-Z]{4,}\b""").containsMatchIn(value.replace(placeholders, "")) }
        assertWithMessage("Strings written in capitals").that(bad).isEmpty()
    }

    @Test
    fun oneNameForTransferringTheAdminRole() {
        // Spec 7: the same action keeps the same name. The row says "Transfer admin role".
        val bad = failing { _, value -> Regex("""\bhand(ing)? (it )?over\b""", RegexOption.IGNORE_CASE).containsMatchIn(value) }
        assertWithMessage("Strings naming the admin transfer differently").that(bad).isEmpty()
    }
}
