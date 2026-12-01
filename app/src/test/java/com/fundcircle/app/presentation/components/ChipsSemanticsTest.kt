package com.fundcircle.app.presentation.components

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createAndroidComposeRule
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
}
