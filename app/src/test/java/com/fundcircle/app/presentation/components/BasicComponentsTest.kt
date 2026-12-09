package com.fundcircle.app.presentation.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BasicComponentsTest {

    @get:Rule
    val rule = createComposeRule()

    private fun show(fontScale: Float = 1f, content: @Composable () -> Unit) {
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    content()
                }
            }
        }
    }

    @Test
    fun chipRow_click_reportsIndex_andMarksSelection() {
        var picked = -1
        show { ChipRow(listOf("All", "Money in", "Money out"), selectedIndex = 0, onSelect = { picked = it }) }

        rule.onNodeWithText("All").assertIsSelected()
        rule.onNodeWithText("Money in").assertIsNotSelected()
        rule.onNodeWithText("Money out").performClick()
        assertThat(picked).isEqualTo(2)
    }

    @Test
    fun primaryButton_disabled_doesNotClick() {
        var clicks = 0
        show { PrimaryButton(text = "Save deposit", onClick = { clicks++ }, enabled = false) }

        rule.onNodeWithText("Save deposit").assertIsNotEnabled().performClick()
        assertThat(clicks).isEqualTo(0)
    }

    @Composable
    private fun TouchTargets() {
        androidx.compose.foundation.layout.Column {
            Chip(text = "Money in", selected = false, onClick = {})
            PrimaryButton(text = "Save deposit", onClick = {})
            FloatingPrimaryButton(text = "Add entry", icon = Icons.Outlined.Add, onClick = {})
            RoundIconButton(icon = Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", onClick = {})
        }
    }

    private fun assertTouchTargets() {
        rule.onNodeWithText("Money in").assertHeightIsAtLeast(40.dp)
        rule.onNodeWithText("Save deposit").assertHeightIsAtLeast(48.dp)
        rule.onNodeWithText("Add entry").assertHeightIsAtLeast(48.dp)
        rule.onNodeWithContentDescription("Back").assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun touchTargets_meetMinimums() {
        show { TouchTargets() }
        assertTouchTargets()
    }

    @Test
    fun touchTargets_meetMinimums_atFontScale2() {
        show(fontScale = 2f) { TouchTargets() }
        assertTouchTargets()
    }

    @Test
    fun avatarStack_showsAtMostFour() {
        show { AvatarStack(listOf("AA", "BB", "CC", "DD", "EE", "FF"), modifier = Modifier.testTag("stack")) }

        // Initials are hidden from screen readers, so the count is read from the width: four
        // 30dp avatars overlapping by 9dp, the same as a stack of exactly four.
        rule.onNodeWithTag("stack").assertWidthIsEqualTo(93.dp)
        // Hidden from TalkBack but still drawn: the first four, in order, and not the rest.
        listOf("AA", "BB", "CC", "DD").forEach { rule.onNodeWithText(it, useUnmergedTree = true).assertExists() }
        listOf("EE", "FF").forEach { rule.onNodeWithText(it, useUnmergedTree = true).assertDoesNotExist() }
    }

    @Test
    fun avatarStack_isAsWideAsItsOverlappingAvatars() {
        show { AvatarStack(listOf("AA", "BB", "CC", "DD"), modifier = Modifier.testTag("stack")) }
        // 30dp each, overlapping by 9dp: 30 + 3 * 21
        rule.onNodeWithTag("stack").assertWidthIsEqualTo(93.dp)
    }

    @Test
    fun emptyState_withoutAction_hasNoButton() {
        show { EmptyState(title = "No entries yet", message = "Entries appear here once they are added.") }

        rule.onNodeWithText("No entries yet").assertExists()
        rule.onAllNodes(hasClickAction()).assertCountEquals(0)
    }

    @Test
    fun emptyState_withAction_runsIt() {
        var added = false
        show {
            EmptyState(
                title = "No entries yet",
                message = "Entries appear here once they are added.",
                actionLabel = "Add the first entry",
                onAction = { added = true }
            )
        }

        rule.onNodeWithText("Add the first entry").performClick()
        assertThat(added).isTrue()
    }
}
