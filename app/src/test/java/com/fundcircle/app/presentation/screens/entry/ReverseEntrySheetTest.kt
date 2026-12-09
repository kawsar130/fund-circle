package com.fundcircle.app.presentation.screens.entry

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Reverse entry (spec 6.6). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ReverseEntrySheetTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val confirmed = mutableListOf<String>()
    private var dismissed = 0

    private fun show(isReversing: Boolean = false, error: UiText? = null) {
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                ReverseEntrySheet(isReversing = isReversing, error = error, onConfirm = { confirmed += it }, onDismiss = { dismissed++ })
            }
        }
    }

    private fun reason() = rule.onNodeWithContentDescription("Reason")
    private fun button() = rule.onNodeWithText("Reverse entry")

    @Test
    fun showsTitleAndSentence() {
        show()
        rule.onNodeWithText("Reverse this entry?").assertExists()
        rule.onNodeWithText("The entry stays in the record, marked as reversed, and the balance is corrected.").assertExists()
    }

    @Test
    fun reverseButton_needsFiveCharacters() {
        show()
        button().assertIsNotEnabled()
        reason().performTextInput("  abcd ")
        button().assertIsNotEnabled()
        reason().performTextReplacement("abcde")
        button().assertIsEnabled().performClick()
        assertThat(confirmed).containsExactly("abcde")
    }

    @Test
    fun reason_stopsAt250() {
        show()
        reason().performTextInput("a".repeat(250))
        reason().performTextInput("b")
        reason().assertTextEquals("a".repeat(250))
    }

    @Test
    fun failedReversal_keepsSheetAndReason() {
        show(error = UiText.DynamicString("This entry was already reversed."))
        rule.onNodeWithText("This entry was already reversed.").assertExists()
        reason().performTextInput("Entered twice")
        button().assertIsEnabled()
        assertThat(dismissed).isEqualTo(0)
    }

    @Test
    fun whileReversing_buttonIsDisabled() {
        show(isReversing = true)
        reason().performTextInput("Entered twice")
        button().assertIsNotEnabled()
    }

    @Test
    fun cancel_dismisses() {
        show()
        rule.onNodeWithText("Cancel").performClick()
        assertThat(dismissed).isEqualTo(1)
    }

    private fun showContent(isReversing: Boolean = false) {
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                ReverseEntryContent(isReversing = isReversing, error = null, onConfirm = { confirmed += it }, onCancel = { dismissed++ })
            }
        }
    }

    @Test
    fun back_closesTheSheet() {
        showContent()
        rule.activity.onBackPressedDispatcher.onBackPressed()
        rule.waitForIdle()
        assertThat(dismissed).isEqualTo(1)
    }

    @Test
    fun back_whileReversing_doesNothing() {
        // The sheet must not hide mid-reversal: a hidden sheet left composed blocks the screen.
        showContent(isReversing = true)
        rule.activity.onBackPressedDispatcher.onBackPressed()
        rule.waitForIdle()
        assertThat(dismissed).isEqualTo(0)
        button().assertExists()
    }

    @Test
    fun typedReason_survivesTheScreenBeingRecreated() {
        val restore = StateRestorationTester(rule)
        restore.setContent {
            FundCircleTheme(darkTheme = false) {
                ReverseEntryContent(isReversing = false, error = null, onConfirm = { confirmed += it }, onCancel = { dismissed++ })
            }
        }
        reason().performTextInput("Entered twice")

        restore.emulateSavedInstanceStateRestore()

        reason().assertTextEquals("Entered twice")
        button().assertIsEnabled()
    }

    @Test
    fun pastingALongReason_keepsTheFirst250Characters() {
        show()

        reason().performTextInput("x".repeat(300))

        reason().assert(hasText("x".repeat(250)))
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun typingAtTheStartOfAFullReason_isRefused_andKeepsItsLastCharacter() {
        show()
        val full = "a".repeat(249) + "z"
        reason().performTextInput(full)

        reason().performTextInputSelection(TextRange(0))
        reason().performTextInput("X")

        reason().assertTextEquals(full)
    }

    @Test
    @OptIn(ExperimentalTestApi::class)
    fun aRefusedKeystroke_leavesTheCursorWhereItWas() {
        show()
        reason().performTextInput("a".repeat(250))
        reason().performTextInputSelection(TextRange(3))

        reason().performTextInput("XYZ")

        reason().assert(SemanticsMatcher.expectValue(SemanticsProperties.TextSelectionRange, TextRange(3)))
    }
}
