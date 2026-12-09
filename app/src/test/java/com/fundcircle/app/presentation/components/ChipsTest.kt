package com.fundcircle.app.presentation.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Native graphics so the label is measured with the real typeface. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ChipsTest {

    @get:Rule
    val rule = createComposeRule()

    /** Android 8 to 13 scale text linearly; Robolectric runs Android 14, which scales large text less. */
    private class LinearDensity(override val density: Float, override val fontScale: Float) : Density {
        override fun TextUnit.toDp(): Dp = Dp(value * fontScale)
        override fun Dp.toSp(): TextUnit = (value / fontScale).sp
    }

    @Test
    fun chip_atFontScale2_growsToFitItsLabel() {
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides LinearDensity(density.density, fontScale = 2f)) {
                    Chip(text = "Money in", selected = true, onClick = {})
                }
            }
        }
        val results = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText("Money in", useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsActions.GetTextLayoutResult].action!!(results)
        val pill = rule.onNodeWithTag(CHIP_PILL_TEST_TAG, useUnmergedTree = true).fetchSemanticsNode().size

        // multiParagraph.height is the text's full height; size.height is capped at the pill's height.
        assertThat(pill.height.toFloat()).isAtLeast(results.single().multiParagraph.height)
    }
}
