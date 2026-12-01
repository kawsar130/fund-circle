package com.fundcircle.app.presentation.components

import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
}
