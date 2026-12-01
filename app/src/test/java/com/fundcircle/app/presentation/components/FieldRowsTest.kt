package com.fundcircle.app.presentation.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.fundcircle.app.presentation.theme.FundCircleTheme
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

        val config = rule.onNodeWithText("Enter a name", useUnmergedTree = true).fetchSemanticsNode().config
        assertThat(config[SemanticsProperties.LiveRegion]).isEqualTo(LiveRegionMode.Polite)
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
}
