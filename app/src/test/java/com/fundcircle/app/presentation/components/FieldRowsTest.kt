package com.fundcircle.app.presentation.components

import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.fundcircle.app.presentation.theme.LightColorScheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class FieldRowsTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun field(label: String) = rule.onNode(hasSetTextAction() and hasContentDescription(label))

    @Test
    fun fieldRow_error_isAnErrorAndAnnounced() {
        rule.setContent { FundCircleTheme { FieldRow(label = "Relationship", value = null, error = "Choose one") } }

        val config = rule.onNodeWithText("Relationship").fetchSemanticsNode().config
        assertThat(config[SemanticsProperties.Error]).isEqualTo("Choose one")
        assertThat(config[SemanticsProperties.LiveRegion]).isEqualTo(LiveRegionMode.Polite)
    }

    @Test
    fun fieldInputRow_error_isAnnounced() {
        rule.setContent { FundCircleTheme { FieldInputRow(label = "Name", value = "", onValueChange = {}, error = "Enter a name") } }

        assertThat(nodeInfo("Name").liveRegion).isEqualTo(View.ACCESSIBILITY_LIVE_REGION_POLITE)
    }

    @Test
    fun fieldInputRow_disabled_cannotBeFocusedOrEdited() {
        rule.setContent { FundCircleTheme { FieldInputRow(label = "Name", value = "Land fund", onValueChange = {}, enabled = false) } }

        // A disabled field drops its SetText action, so it is found by its label.
        val disabled = rule.onNode(hasContentDescription("Name") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
        disabled.assertIsNotEnabled()
        disabled.assert(SemanticsMatcher.keyNotDefined(SemanticsActions.SetText))
        rule.onNodeWithText("Name").performClick()
        assertThat(disabled.fetchSemanticsNode().config.getOrElse(SemanticsProperties.Focused) { false }).isFalse()
    }

    @Test
    fun fieldInputRow_autoFocus_focusesWhenItAppears() {
        rule.setContent { FundCircleTheme { FieldInputRow(label = "National ID", value = "", onValueChange = {}, autoFocus = true) } }
        rule.waitForIdle()

        field("National ID").assertIsFocused()
    }

    /** What TalkBack receives for the node holding [text]. */
    private fun nodeInfo(text: String): AccessibilityNodeInfo {
        val id = rule.onNodeWithText(text).fetchSemanticsNode().id
        fun find(view: View): View? = when {
            view.javaClass.simpleName == "AndroidComposeView" -> view
            view is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { find(view.getChildAt(it)) }
            else -> null
        }
        return find(rule.activity.window.decorView)!!.accessibilityNodeProvider!!.createAccessibilityNodeInfo(id)!!
    }

    @Test
    fun fieldInputRow_errorAppearing_turnsTheRowIntoALiveRegion() {
        var error by mutableStateOf<String?>(null)
        rule.setContent { FundCircleTheme { FieldInputRow(label = "Name", value = "", onValueChange = {}, error = error) } }
        val before = nodeInfo("Name")
        assertThat(before.liveRegion).isEqualTo(View.ACCESSIBILITY_LIVE_REGION_NONE)

        error = "Enter a name"
        rule.waitForIdle()

        // The same node TalkBack already knows changes, so the new error is read out.
        val after = nodeInfo("Name")
        assertThat(after.liveRegion).isEqualTo(View.ACCESSIBILITY_LIVE_REGION_POLITE)
        assertThat(rule.onNodeWithText("Name").fetchSemanticsNode().id).isEqualTo(rule.onNodeWithText("Enter a name").fetchSemanticsNode().id)
    }

    @Test
    fun fieldRow_error_isReadOnce() {
        rule.setContent { FundCircleTheme { FieldRow(label = "Relationship", value = null, error = "Choose one") } }

        // The row's own node carries the error; TalkBack builds the spoken label from its child
        // nodes, so the visible error text must not be one of them, or it is read twice.
        assertThat(nodeInfo("Relationship").error?.toString()).isEqualTo("Choose one")
        rule.onNodeWithText("Choose one", useUnmergedTree = true)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.HideFromAccessibility))
    }

    @Test
    fun fieldInputRow_disabled_looksDisabled() {
        rule.setContent { FundCircleTheme(darkTheme = false) { FieldInputRow(label = "Name", value = "Land fund", onValueChange = {}, enabled = false) } }

        val results = mutableListOf<TextLayoutResult>()
        rule.onNode(hasContentDescription("Name") and SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
            .fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(results)
        assertThat(results.single().layoutInput.style.color).isEqualTo(LightColorScheme.onSurfaceVariant)
    }

    @Test
    fun fieldInputRow_autoFocus_doesNotRefocusAfterReEnabling() {
        var enabled by mutableStateOf(true)
        lateinit var focus: FocusManager
        rule.setContent {
            focus = LocalFocusManager.current
            FundCircleTheme { FieldInputRow(label = "National ID", value = "", onValueChange = {}, autoFocus = true, enabled = enabled) }
        }
        rule.waitForIdle()
        rule.runOnIdle { focus.clearFocus() }

        enabled = false
        rule.waitForIdle()
        enabled = true
        rule.waitForIdle()

        field("National ID").assertIsNotFocused()
    }

    @Test
    fun fieldInputRow_autoFocus_opensTheKeyboard() {
        var shown = 0
        val keyboard = object : SoftwareKeyboardController {
            override fun show() { shown++ }
            override fun hide() {}
        }
        rule.setContent {
            CompositionLocalProvider(LocalSoftwareKeyboardController provides keyboard) {
                FundCircleTheme { FieldInputRow(label = "National ID", value = "", onValueChange = {}, autoFocus = true) }
            }
        }
        rule.waitForIdle()

        // On Android 8–10 focusing alone may not bring the keyboard up.
        assertThat(shown).isEqualTo(1)
    }

    @Test
    fun fieldInputRow_autoFocus_focusesAgainAfterTheScreenIsRecreated() {
        val restore = StateRestorationTester(rule)
        restore.setContent { FundCircleTheme { FieldInputRow(label = "National ID", value = "", onValueChange = {}, autoFocus = true) } }
        rule.waitForIdle()

        // Rotating the phone rebuilds the screen; the sheet comes back and its field should be ready again.
        restore.emulateSavedInstanceStateRestore()
        rule.waitForIdle()

        field("National ID").assertIsFocused()
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun fieldInputRow_atItsLimit_refusesTyping_andKeepsTheCursor() {
        var note by mutableStateOf("a".repeat(9) + "z")
        rule.setContent { FundCircleTheme { FieldInputRow(label = "Note", value = note, onValueChange = { note = it }, maxLength = 10) } }
        field("Note").performClick()
        field("Note").performTextInputSelection(TextRange(3))

        field("Note").performTextInput("XYZ")

        assertThat(note).isEqualTo("a".repeat(9) + "z")
        field("Note").assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(3)))
    }

    @Test
    fun fieldInputRow_textSetFromOutside_isShown() {
        var note by mutableStateOf("Half of March")
        rule.setContent { FundCircleTheme { FieldInputRow(label = "Note", value = note, onValueChange = { note = it }, maxLength = 250) } }

        note = ""
        rule.waitForIdle()

        field("Note").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun fieldInputRow_aPasteCutToFit_putsTheCursorAfterWhatWasKept() {
        var note by mutableStateOf("abcd")
        rule.setContent { FundCircleTheme { FieldInputRow(label = "Note", value = note, onValueChange = { note = it }, maxLength = 5) } }
        field("Note").performClick()
        field("Note").performTextInputSelection(TextRange(2))

        field("Note").performTextInput("XYZ")
        rule.waitForIdle()

        assertThat(note).isEqualTo("abXcd")
        field("Note").assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(3)))
    }

    @Test
    fun fieldInputRow_filter_keepsOnlyWhatTheRuleAllows() {
        var phone by mutableStateOf("")
        rule.setContent {
            FundCircleTheme {
                FieldInputRow(label = "Phone", value = phone, onValueChange = { phone = it }, filter = { it.filter(Char::isDigit).take(4) })
            }
        }

        field("Phone").performTextInput("+88 017")
        rule.waitForIdle()
        assertThat(phone).isEqualTo("8801")
        field("Phone").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("8801")))

        // A letter, or a fifth digit, changes nothing.
        field("Phone").performTextInput("a")
        field("Phone").performTextInput("5")
        rule.waitForIdle()
        assertThat(phone).isEqualTo("8801")
        field("Phone").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("8801")))
    }

    @Test
    fun fieldInputRow_sendsEachEdit_butNotTextSetFromOutside() {
        var name by mutableStateOf("Rahim")
        val sent = mutableListOf<String>()
        rule.setContent { FundCircleTheme { FieldInputRow(label = "Name", value = name, onValueChange = { sent += it; name = it }) } }
        rule.waitForIdle()
        assertThat(sent).isEmpty()

        field("Name").performTextInput("a")
        rule.waitForIdle()
        name = ""
        rule.waitForIdle()

        assertThat(sent).containsExactly("Rahima")
        field("Name").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
    }

    @Test
    fun fieldInputRow_aViewModelTrailingBehind_neverUndoesTyping() {
        var name by mutableStateOf("")
        val sent = mutableListOf<String>()
        // The ViewModel's copy lags: edits are recorded, and handed back later.
        rule.setContent { FundCircleTheme { FieldInputRow(label = "Name", value = name, onValueChange = { sent += it }) } }

        field("Name").performTextInput("a")
        field("Name").performTextInput("b")
        name = "a"
        rule.waitForIdle()
        name = "ab"
        rule.waitForIdle()

        assertThat(sent).containsExactly("a", "ab").inOrder()
        field("Name").assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("ab")))
    }

    @Test
    fun fieldRow_disabled_isDisabledForTalkBack() {
        rule.setContent { FundCircleTheme { FieldRow(label = "Currency", value = "Taka", onClick = {}, enabled = false) } }

        assertThat(nodeInfo("Currency").isEnabled).isFalse()
    }

    @Test
    fun fieldRow_enabled_isEnabledForTalkBack() {
        rule.setContent { FundCircleTheme { FieldRow(label = "Currency", value = "Taka", onClick = {}) } }

        assertThat(nodeInfo("Currency").isEnabled).isTrue()
    }
}

