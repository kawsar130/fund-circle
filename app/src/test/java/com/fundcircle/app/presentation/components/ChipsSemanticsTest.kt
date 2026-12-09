package com.fundcircle.app.presentation.components

import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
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
class ChipsSemanticsTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun chipRow_tellsScreenReadersEachChipsPosition() {
        rule.setContent {
            FundCircleTheme {
                ChipRow(options = listOf("All", "Money in", "Money out"), selectedIndex = 1, onSelect = {}) {
                    Chip(text = "Filters", selected = false, onClick = {})
                }
            }
        }

        val item = rule.onNodeWithText("Money in").fetchSemanticsNode().config[SemanticsProperties.CollectionItemInfo]
        assertThat(item.columnIndex).isEqualTo(1)
        val collection = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.CollectionInfo)).fetchSemanticsNode()
            .config[SemanticsProperties.CollectionInfo]
        assertThat(collection.columnCount).isEqualTo(3)
        // An extra chip such as Filters is not one of the choices.
        assertThat(rule.onNodeWithText("Filters").fetchSemanticsNode().config.contains(SemanticsProperties.CollectionItemInfo)).isFalse()
    }

    /** What TalkBack actually receives, which can differ from the Compose semantics. */
    private fun nodeInfo(text: String): AccessibilityNodeInfo {
        val id = rule.onNodeWithText(text).fetchSemanticsNode().id
        fun find(view: View): View? = when {
            view.javaClass.simpleName == "AndroidComposeView" -> view
            view is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { find(view.getChildAt(it)) }
            else -> null
        }
        val composeView = find(rule.activity.window.decorView)!!
        return composeView.accessibilityNodeProvider!!.createAccessibilityNodeInfo(id)!!
    }

    @Test
    fun aTrailingChip_isNotCountedAsAChoice_inWhatTalkBackReceives() {
        rule.setContent {
            FundCircleTheme {
                ChipRow(options = listOf("All", "Money in", "Money out"), selectedIndex = 0, onSelect = {}) {
                    Chip(text = "Filters", selected = false, onClick = {})
                }
            }
        }

        assertThat(nodeInfo("Money out").collectionItemInfo.columnIndex).isEqualTo(2)
        assertThat(nodeInfo("Filters").collectionItemInfo).isNull()
    }
}
