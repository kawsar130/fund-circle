package com.fundcircle.app.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fundcircle.app.presentation.common.MoneyDirection
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Native graphics so text is measured with the real typeface; a phone-sized screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class HeaderComponentsTest {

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

    private fun amountNode(digits: String) = rule.onNodeWithText(digits, substring = true, useUnmergedTree = true)

    @Test
    fun heroAmount_longValue_staysOnOneLine() {
        show { HeroAmount(label = "Balance", currencySymbol = "৳", amount = "999,999,999,999") }

        val layout = amountNode("999,999,999,999").layout()
        assertThat(layout.lineCount).isEqualTo(1)
        assertThat(layout.layoutInput.style.fontSize.value).isAtLeast(40f)
        assertThat(layout.layoutInput.style.fontSize.value).isLessThan(68f)
        assertThat(layout.size.width.toFloat()).isAtLeast(layout.multiParagraph.maxIntrinsicWidth - 1f)
    }

    /** Android 8 to 13 scale text linearly; Robolectric runs Android 14, which scales large text less. */
    private class LinearDensity(override val density: Float, override val fontScale: Float) : Density {
        override fun TextUnit.toDp(): Dp = Dp(value * fontScale)
        override fun Dp.toSp(): TextUnit = (value / fontScale).sp
    }

    @Test
    fun heroAmount_atFontScale2_stillShowsEveryDigit() {
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides LinearDensity(density.density, fontScale = 2f)) {
                    // A 320dp phone, the narrowest Android 8 devices, with the largest text.
                    Box(Modifier.width(320.dp)) {
                        HeroAmount(label = "Balance", currencySymbol = "৳", amount = "999,999,999,999")
                    }
                }
            }
        }
        // Showing the whole balance matters more than the 40sp floor: a cut-off balance misstates money.
        val layout = amountNode("999,999,999,999").layout()
        assertThat(layout.lineCount).isEqualTo(1)
        assertThat(layout.size.width.toFloat()).isAtLeast(layout.multiParagraph.maxIntrinsicWidth - 1f)
    }

    @Test
    fun heroAmount_negative_putsTheMinusBeforeTheSymbol() {
        show { HeroAmount(label = "Balance", currencySymbol = "৳", amount = "500", isNegative = true) }
        rule.onNodeWithText("\u2212৳", substring = true, useUnmergedTree = true).assertExists()
    }

    @Test
    fun heroAmount_spansTheFullWidth_soItNeverWraps() {
        // On a real phone, the negative letter spacing makes the measured width slightly smaller
        // than the line breaker needs; laid out at exactly that width, the text wrapped and the
        // single-line limit hid digits. The amount is laid out across the full width instead.
        show { HeroAmount(label = "Balance", currencySymbol = "৳", amount = "250,009", modifier = Modifier.testTag("hero")) }
        val hero = rule.onNodeWithTag("hero").fetchSemanticsNode().size.width
        val amount = amountNode("250,009").fetchSemanticsNode().size.width
        val sidePadding = (2 * 20 * rule.density.density).toInt()
        assertThat(amount).isEqualTo(hero - sidePadding)
    }

    @Test
    fun heroAmount_shortValue_usesFullSize() {
        show { HeroAmount(label = "Balance", currencySymbol = "৳", amount = "86,500", summary = "৳95,000 paid in, ৳8,500 spent") }

        assertThat(amountNode("86,500").layout().layoutInput.style.fontSize).isEqualTo(68.sp)
        rule.onNodeWithText("৳95,000 paid in, ৳8,500 spent").assertExists()
    }

    @Test
    fun amountField_filtersInput() {
        var digits = "unset"
        show { AmountField(contentDescription = "Amount", digits = "", onDigitsChange = { digits = it }, currencySymbol = "৳") }

        rule.onNode(hasSetTextAction()).performTextInput("৳5,000")
        rule.waitForIdle()
        assertThat(digits).isEqualTo("5000")
    }

    @Test
    fun amountField_dropsAPastedFraction_andShowsTheRestGrouped() {
        var digits = "unset"
        show { AmountField(contentDescription = "Amount", digits = "", onDigitsChange = { digits = it }, currencySymbol = "৳") }

        rule.onNode(hasSetTextAction()).performTextInput("5,000.00")
        rule.waitForIdle()

        assertThat(digits).isEqualTo("5000")
        rule.onNode(hasSetTextAction()).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("5,000")))
    }

    @Test
    fun amountField_refusesADecimalPointAndLeadingZeros() {
        var digits by mutableStateOf("")
        show { AmountField(contentDescription = "Amount", digits = digits, onDigitsChange = { digits = it }, currencySymbol = "৳") }
        val field = rule.onNode(hasSetTextAction())

        field.performTextInput("0")
        field.performTextInput("12")
        field.performTextInput(".")

        assertThat(digits).isEqualTo("12")
        field.assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("12")))
    }

    @Test
    fun amountField_atTwelveDigits_refusesMore() {
        var digits by mutableStateOf("999999999999")
        show { AmountField(contentDescription = "Amount", digits = digits, onDigitsChange = { digits = it }, currencySymbol = "৳") }

        rule.onNode(hasSetTextAction()).performTextInput("1")
        rule.waitForIdle()

        assertThat(digits).isEqualTo("999999999999")
    }

    @Test
    fun amountField_typedDigits_showGrouped() {
        var digits by mutableStateOf("")
        show { AmountField(contentDescription = "Amount", digits = digits, onDigitsChange = { digits = it }, currencySymbol = "৳") }

        rule.onNode(hasSetTextAction()).performTextInput("1250000")
        rule.waitForIdle()

        assertThat(digits).isEqualTo("1250000")
        assertThat(rule.onNode(hasSetTextAction()).layout().layoutInput.text.text).isEqualTo("1,250,000")
    }

    @Test
    fun amountField_clearedByTheViewModel_isEmptyAgain() {
        var digits by mutableStateOf("5000")
        show { AmountField(contentDescription = "Amount", digits = digits, onDigitsChange = { digits = it }, currencySymbol = "৳") }

        digits = ""
        rule.waitForIdle()

        rule.onNode(hasSetTextAction()).assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
    }

    @Test
    fun amountField_showsGroupedDigits() {
        show { AmountField(contentDescription = "Amount", digits = "1250000", onDigitsChange = {}, currencySymbol = "৳") }
        rule.onNodeWithText("1,250,000", substring = true, useUnmergedTree = true).assertExists()
    }

    @Test
    fun amountField_isCentred() {
        show { AmountField(contentDescription = "Amount", digits = "5000", onDigitsChange = {}, currencySymbol = "৳", modifier = Modifier.testTag("amount")) }

        val box = rule.onNodeWithTag("amount").fetchSemanticsNode().boundsInRoot
        val symbol = rule.onNodeWithText("৳", substring = true, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val fieldNode = rule.onNode(hasSetTextAction())
        val field = fieldNode.fetchSemanticsNode().boundsInRoot
        // Where the digits end, not where the field's box ends: the field must hug its text.
        val digitsRight = field.left + fieldNode.layout().getLineRight(0)
        val groupCentre = (symbol.left + digitsRight) / 2
        assertThat(abs(groupCentre - box.center.x)).isAtMost(2 * rule.density.density)
    }

    @Test
    fun amountField_tapOnSymbol_focusesTheField() {
        show { AmountField(contentDescription = "Amount", digits = "", onDigitsChange = {}, currencySymbol = "৳") }
        rule.onNodeWithText("৳", substring = true, useUnmergedTree = true).performClick()
        rule.onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun amountField_isNamed() {
        show { AmountField(contentDescription = "Amount", digits = "5000", onDigitsChange = {}, currencySymbol = "৳") }
        rule.onNode(hasSetTextAction() and hasContentDescription("Amount")).assertExists()
    }

    @Test
    fun topBar_centresTitle_betweenSlots() {
        show {
            TopBar(
                modifier = Modifier.testTag("bar"),
                title = "Uttara land fund",
                navigation = { RoundIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onClick = {}) },
                actions = {
                    RoundIconButton(Icons.Outlined.Search, "Search", onClick = {})
                    RoundIconButton(Icons.Outlined.IosShare, "Export", onClick = {})
                }
            )
        }
        val bar = rule.onNodeWithTag("bar").fetchSemanticsNode().boundsInRoot
        val title = rule.onNodeWithText("Uttara land fund").fetchSemanticsNode().boundsInRoot
        val oneDp = rule.density.density
        assertThat(abs(title.center.x - bar.center.x)).isAtMost(oneDp)
    }

    @Test
    fun heroAmount_directionIn_prefixesPlus() {
        show { HeroAmount(label = null, currencySymbol = "৳", amount = "5,000", direction = MoneyDirection.In) }
        amountNode("+৳").assertExists()
    }

    @Test
    fun heroAmount_directionOut_prefixesMinus() {
        show { HeroAmount(label = null, currencySymbol = "৳", amount = "8,500", direction = MoneyDirection.Out) }
        amountNode("\u2212৳").assertExists()
    }

    @Test
    fun heroAmount_withoutLabel_showsNoLabelRow() {
        show { HeroAmount(label = null, currencySymbol = "৳", amount = "8,500", summary = "Expense: Land survey fee") }
        rule.onAllNodesWithText("Balance").assertCountEquals(0)
        rule.onNodeWithText("Expense: Land survey fee").assertExists()
    }

    @Test
    fun heroAmount_struckThrough_drawsALineThrough() {
        show { HeroAmount(label = null, currencySymbol = "৳", amount = "2,000", direction = MoneyDirection.Out, isStruckThrough = true) }
        assertThat(amountNode("2,000").layout().layoutInput.style.textDecoration).isEqualTo(TextDecoration.LineThrough)
    }

    @Test
    fun avatar_initialsScaleWithSize() {
        // The initials are hidden from screen readers, so their style is checked directly.
        assertThat(avatarInitialsStyle(32.dp).fontSize).isEqualTo(11.sp)
        assertThat(avatarInitialsStyle(64.dp).fontSize).isEqualTo(22.sp)

        // And as drawn: the text nodes are still in the unmerged tree.
        show {
            androidx.compose.foundation.layout.Column {
                Avatar(initials = "KA")
                Avatar(initials = "NA", size = 64.dp)
            }
        }
        assertThat(rule.onNodeWithText("KA", useUnmergedTree = true).layout().layoutInput.style.fontSize).isEqualTo(11.sp)
        assertThat(rule.onNodeWithText("NA", useUnmergedTree = true).layout().layoutInput.style.fontSize).isEqualTo(22.sp)
    }

    @Test
    fun amountField_opensADigitsOnlyPad() {
        // NumberPassword is the only Android pad with no "." or "," key. A plain number pad has one,
        // and typing 12.5 one key at a time would enter 125 (Invariant 1: whole amounts only).
        assertThat(AmountFieldKeyboard.keyboardType).isEqualTo(androidx.compose.ui.text.input.KeyboardType.NumberPassword)
    }
}
