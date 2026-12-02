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
        val bad = failing { _, value -> value.codePoints().anyMatch(::isDecorative) }
        assertWithMessage("Strings with emoji or decorative symbols").that(bad).isEmpty()
    }

    @Test
    fun theWordingChecksCatchWhatTheyShould() {
        // The rules themselves are tested on samples, since strings.xml happens to pass today.
        for (bad in listOf("⏰ Reminder", "▶ Play", "⭐ Saved", "• Item", "Go ⬆", "Fund Circle™", "1⃣")) {
            assertWithMessage("decorative: $bad").that(bad.codePoints().anyMatch(::isDecorative)).isTrue()
        }
        assertWithMessage("plain text with ৳, –, −, ’ and €").that("৳500 – €20… −৳8,500 isn’t".codePoints().anyMatch(::isDecorative)).isFalse()
        for (name in listOf("Fund Circle", "fund circle", "FUND CIRCLE")) {
            assertWithMessage("app name: $name").that(namesTheApp(name)).isTrue()
        }
        assertWithMessage("ordinary wording").that(namesTheApp("Your circles")).isFalse()
    }

    @Test
    fun noRetiredWords() {
        val retired = Regex("""\b(stakeholders?|ledgers?|transactions?|kyc|governance)\b""", RegexOption.IGNORE_CASE)
        // "Bank & transaction charges" names a kind of expense in the bank's own words.
        val allowed = setOf("expense_category_bank_and_transaction_charges")
        val bad = failing { name, value ->
            name !in allowed && (retired.containsMatchIn(value) || (name != "app_name" && namesTheApp(value)))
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

/** Emoji and decorative symbols the app's wording never uses (spec 7). */
private fun isDecorative(cp: Int): Boolean =
    cp in 0x2190..0x21FF || // arrows
        cp in 0x2300..0x23FF || // technical symbols (⏰ ⏳)
        cp in 0x25A0..0x25FF || // geometric shapes (▶ ●)
        cp in 0x2600..0x27BF || // symbols and dingbats
        cp in 0x2B00..0x2BFF || // more arrows and stars (⬆ ⭐)
        cp in 0x1F000..0x1FAFF || // emoji
        cp == 0x2022 || cp == 0x2122 || cp == 0x2139 || // • ™ ℹ
        cp == 0x20E3 || cp == 0x200D || cp == 0xFE0F // keycap, emoji joiner, emoji style

/** "Fund Circle" as a thing in the app is "circle" (spec 7); only app_name may say it. */
private fun namesTheApp(value: String): Boolean = value.contains("fund circle", ignoreCase = true)
