package com.fundcircle.app

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Test
import java.io.File

/**
 * Keeps string names honest about who uses them (audit N5).
 *
 * Every string starts with a family prefix from [FAMILIES]. A screen's prefix (`home_`, `entry_`,
 * ...) is used only by that screen's package under presentation/screens/. Text that more than one
 * screen needs, or that shared code (common, components, core) shows, goes in a shared family:
 * `common_` for words, `error_` for errors, or one of the vocabulary families. A `common_` or
 * `error_` string that only one screen uses belongs to that screen instead.
 *
 * Reads strings.xml and the source files directly.
 */
class StringNamesTest {

    private val main: File = listOf("src/main", "app/src/main").map(::File).first { it.isDirectory }

    private val names: List<String> by lazy {
        Regex("""<(?:string|plurals) name="([a-z0-9_]+)"""")
            .findAll(File(main, "res/values/strings.xml").readText())
            .map { it.groupValues[1] }
            .toList()
    }

    /** Each string name → the areas that use it: a screen package such as "members/detail", or [SHARED_CODE]. */
    private val users: Map<String, Set<String>> by lazy {
        val reference = Regex("""R\.(?:string|plurals)\.([a-z0-9_]+)|@string/([a-z0-9_]+)""")
        val found = mutableMapOf<String, MutableSet<String>>()
        main.walkTopDown()
            .filter { it.isFile && it.extension in setOf("kt", "xml") && it.name != "strings.xml" }
            .forEach { file ->
                val area = areaOf(file.invariantSeparatorsPath)
                reference.findAll(file.readText()).forEach { match ->
                    val name = match.groupValues[1].ifEmpty { match.groupValues[2] }
                    found.getOrPut(name) { mutableSetOf() } += area
                }
            }
        found
    }

    @Test
    fun everyStringBelongsToAFamily() {
        val orphans = names.filter { familyOf(it) == null }
        assertWithMessage("Strings without a known prefix; use a screen's prefix or a shared family (StringNamesTest.FAMILIES)")
            .that(orphans).isEmpty()
    }

    @Test
    fun screenStringsStayOnTheirScreen() {
        val strays = names.mapNotNull { name ->
            val screen = familyOf(name)?.screen ?: return@mapNotNull null
            val others = users[name].orEmpty() - screen
            if (others.isEmpty()) null else "$name (a $screen string) is used by $others; move it to common_ or error_"
        }
        assertWithMessage("Screen strings used outside their screen").that(strays).isEmpty()
    }

    @Test
    fun commonAndErrorStringsAreShared() {
        val single = names.mapNotNull { name ->
            if (familyOf(name)?.prefix !in setOf("common_", "error_")) return@mapNotNull null
            val areas = users[name].orEmpty()
            if (areas.size == 1 && SHARED_CODE !in areas) "$name is used only by ${areas.single()}; give it that screen's prefix" else null
        }
        assertWithMessage("Shared strings that only one screen uses").that(single).isEmpty()
    }

    @Test
    fun theLongestPrefixWins() {
        assertThat(familyOf("entry_row_reversed")?.screen).isNull()
        assertThat(familyOf("entry_summary_deposit")?.screen).isEqualTo("entry")
        assertThat(familyOf("members_title")?.screen).isEqualTo("members")
        assertThat(familyOf("member_joined")?.screen).isEqualTo("members/detail")
        assertThat(familyOf("new_entry_title")?.screen).isEqualTo("newentry")
        assertThat(familyOf("new_circle_title")?.screen).isEqualTo("create")
        assertThat(familyOf("stakeholder_title")).isNull()
        assertThat(areaOf("app/src/main/java/com/fundcircle/app/presentation/screens/members/detail/MemberDetailScreen.kt"))
            .isEqualTo("members/detail")
        assertThat(areaOf("app/src/main/java/com/fundcircle/app/presentation/screens/members/AddMemberSheet.kt"))
            .isEqualTo("members")
        assertThat(areaOf("app/src/main/java/com/fundcircle/app/presentation/components/Rows.kt")).isEqualTo(SHARED_CODE)
    }

    private data class Family(val prefix: String, val screen: String?)

    private fun familyOf(name: String): Family? =
        FAMILIES.filter { name.startsWith(it.prefix) }.maxByOrNull { it.prefix.length }

    private fun areaOf(path: String): String =
        Regex("""/presentation/screens/(members/detail|[a-z]+)/""").find(path)?.groupValues?.get(1) ?: SHARED_CODE

    private companion object {
        const val SHARED_CODE = "shared code"

        /**
         * Every string family, in the order strings.xml lists them. `screen` is the package under
         * presentation/screens/ that alone may use the family (a screen and its sheets); null means
         * any code may.
         */
        val FAMILIES = listOf(
            // Shared
            Family("app_", null),
            Family("notification_", null),
            Family("common_", null),
            Family("error_", null),
            Family("date_", null),
            Family("currency_", null),
            Family("payment_method_", null),
            Family("expense_category_", null),
            Family("relation_", null),
            Family("entry_row_", null),
            Family("fact_", null),
            Family("write_rejected_", null),
            // One screen each, in spec order
            Family("sign_in_", "auth"),
            Family("your_circles_", "yourcircles"),
            Family("delete_account_", "account"),
            Family("home_", "home"),
            Family("activity_", "activity"),
            Family("export_", "activity"),
            Family("filters_", "activity"),
            Family("entry_", "entry"),
            Family("reverse_", "entry"),
            Family("new_entry_", "newentry"),
            Family("members_", "members"),
            Family("member_", "members/detail"),
            Family("add_member_", "members"),
            Family("my_details_", "mydetails"),
            Family("settings_", "settings"),
            Family("new_circle_", "create"),
        )
    }
}
