package com.fundcircle.app.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMade
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.fundcircle.app.presentation.common.MoneyDirection
import com.fundcircle.app.presentation.theme.DarkFundCircleColors
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.fundcircle.app.presentation.theme.LightColorScheme
import com.fundcircle.app.presentation.theme.LightFundCircleColors
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Native graphics so text is measured with the real typeface; a phone-sized screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class RowsTest {

    @get:Rule
    val rule = createComposeRule()

    private fun show(content: @Composable () -> Unit) {
        rule.setContent { FundCircleTheme(darkTheme = false) { Box(Modifier.width(360.dp)) { content() } } }
    }

    private fun SemanticsNodeInteraction.layout(): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(results)
        return results.single()
    }

    private fun text(value: String) = rule.onNodeWithText(value, useUnmergedTree = true)

    @Test
    fun entryRow_pending_appendsWaitingToSync() {
        show {
            EntryRow(
                title = "You", detail = "Today, cash", amount = "+৳5,000",
                direction = MoneyDirection.In, leading = RowLeading.Person("KA", isSelf = true),
                isPendingSync = true
            )
        }
        text("Today, cash, Waiting to sync").assertExists()
    }

    @Test
    fun entryRow_reversed_hasReversedStateDescription_andStruckThroughTitle() {
        show {
            EntryRow(
                title = "Registration fee", detail = "Reversed, entered twice", amount = "−৳2,000",
                direction = MoneyDirection.Out, leading = RowLeading.Icon(Icons.AutoMirrored.Outlined.CallMade),
                isReversed = true
            )
        }
        val row = rule.onNodeWithText("Registration fee").fetchSemanticsNode()
        assertThat(row.config.getOrNull(SemanticsProperties.StateDescription)).isEqualTo("Reversed")
        assertThat(text("Registration fee").layout().layoutInput.style.textDecoration).isEqualTo(TextDecoration.LineThrough)
        assertThat(text("−৳2,000").layout().layoutInput.style.textDecoration).isEqualTo(TextDecoration.LineThrough)
    }

    @Test
    fun entryRow_moneyIn_usesMoneyInColour_reversedUsesInk2() {
        show {
            Column {
                EntryRow(
                    title = "Nasrin Akter", detail = "24 Nov, bank transfer", amount = "+৳10,000",
                    direction = MoneyDirection.In, leading = RowLeading.Person("NA")
                )
                EntryRow(
                    title = "Land survey fee", detail = "Yesterday, paid by Rahim", amount = "−৳8,500",
                    direction = MoneyDirection.Out, leading = RowLeading.Icon(Icons.AutoMirrored.Outlined.CallMade)
                )
                EntryRow(
                    title = "Tanvir Hasan", detail = "Reversed, entered twice", amount = "+৳5,000",
                    direction = MoneyDirection.In, leading = RowLeading.Person("TH"), isReversed = true
                )
            }
        }
        assertThat(text("+৳10,000").layout().layoutInput.style.color).isEqualTo(LightFundCircleColors.moneyIn)
        assertThat(text("−৳8,500").layout().layoutInput.style.color).isEqualTo(LightColorScheme.onSurface)
        assertThat(text("+৳5,000").layout().layoutInput.style.color).isEqualTo(LightColorScheme.onSurfaceVariant)
        assertThat(LightFundCircleColors.moneyIn).isNotEqualTo(DarkFundCircleColors.moneyIn)
    }

    @Test
    fun entryRow_longTitle_keepsAmountVisible() {
        val longName = "Mohammad Abdur Rahman Chowdhury Siddiqui of the Uttara Committee"
        show {
            EntryRow(
                title = longName, detail = "Today, cash", amount = "+৳1,250,000",
                direction = MoneyDirection.In, leading = RowLeading.Person("MA")
            )
        }
        val title = text(longName).layout()
        assertThat(title.lineCount).isEqualTo(1)
        assertThat(title.hasVisualOverflow).isTrue()
        text("+৳1,250,000").assertIsDisplayed()
        // The amount gets all the width its text needs; the title gives way instead.
        val amount = text("+৳1,250,000").layout()
        assertThat(amount.size.width.toFloat()).isAtLeast(amount.multiParagraph.maxIntrinsicWidth - 1f)
    }

    @Test
    fun fieldRow_error_replacesValueWithError() {
        show { FieldRow(label = "Amount", value = "0", error = "Enter an amount of 1 or more") }

        text("Enter an amount of 1 or more").assertExists()
        assertThat(text("Enter an amount of 1 or more").layout().layoutInput.style.color).isEqualTo(LightColorScheme.error)
        rule.onAllNodesWithText("0", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun fieldRow_withoutValue_showsPlaceholder() {
        show { FieldRow(label = "Note", value = null, placeholder = "Optional") }
        text("Optional").assertExists()
    }

    @Test
    fun linkRow_danger_hasNoChevron() {
        show {
            Column {
                LinkRow(text = "All activity", onClick = {})
                LinkRow(text = "Reverse entry", onClick = {}, isDanger = true)
            }
        }
        rule.onAllNodesWithTag(CHEVRON_TEST_TAG, useUnmergedTree = true).assertCountEquals(1)
        assertThat(text("Reverse entry").layout().layoutInput.style.color).isEqualTo(LightColorScheme.error)
    }

    @Test
    fun rows_withClick_meetMinimumHeight() {
        show {
            Column {
                EntryRow(
                    title = "You", detail = "Today, cash", amount = "+৳5,000", direction = MoneyDirection.In,
                    leading = RowLeading.Person("KA", isSelf = true), onClick = {}
                )
                LinkRow(text = "All activity", onClick = {})
                FieldRow(label = "Date", value = "Today", onClick = {})
            }
        }
        rule.onNodeWithText("You").assertHeightIsAtLeast(48.dp)
        rule.onNodeWithText("All activity").assertHeightIsAtLeast(48.dp)
        rule.onNodeWithText("Date").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun fieldInputRow_reportsTypedText() {
        var typed = ""
        show { FieldInputRow(label = "What for", value = "", onValueChange = { typed = it }, placeholder = "Required") }
        text("What for").assertExists()
        text("Required").assertExists()
        rule.onNode(hasSetTextAction()).performTextInput("Land survey")
        // The field reports an edit once it is applied, not inside the keystroke.
        rule.waitForIdle()
        assertThat(typed).isEqualTo("Land survey")
    }

    @Test
    fun fieldInputRow_tapOnLabel_focusesTheField() {
        show { FieldInputRow(label = "What for", value = "", onValueChange = {}, placeholder = "Required") }
        text("What for").performClick()
        rule.onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun fieldInputRow_fieldIsNamedByItsLabel() {
        show { FieldInputRow(label = "What for", value = "", onValueChange = {}) }
        rule.onNode(hasSetTextAction() and hasContentDescription("What for")).assertExists()
    }

    @Test
    fun fieldInputRow_error_isAnnouncedOnTheField() {
        show { FieldInputRow(label = "Reason", value = "Dup", onValueChange = {}, error = "Write at least 5 characters") }
        val field = rule.onNode(hasSetTextAction()).fetchSemanticsNode()
        assertThat(field.config.getOrNull(SemanticsProperties.Error)).isEqualTo("Write at least 5 characters")
    }
}
