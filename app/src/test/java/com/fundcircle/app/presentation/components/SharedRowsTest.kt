package com.fundcircle.app.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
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
class SharedRowsTest {

    @get:Rule
    val rule = createComposeRule()

    private fun show(content: @Composable () -> Unit) {
        rule.setContent { FundCircleTheme(darkTheme = false) { Box(Modifier.width(360.dp)) { content() } } }
    }

    @Test
    fun checkRow_selected_isSelectedRadio() {
        show { CheckRow(text = "Cash", selected = true, onClick = {}) }
        rule.onNodeWithText("Cash", useUnmergedTree = false)
            .assertIsSelected()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
    }

    @Test
    fun checkRow_asAnAction_isAButton_withNoSelection() {
        show { CheckRow(text = "Nasrin Akter", selected = false, onClick = {}, asAction = true) }
        rule.onNodeWithText("Nasrin Akter")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
    }

    @Test
    fun fieldRow_disabled_keepsItsChevron_butCantBeTapped() {
        var clicks = 0
        show { FieldRow(label = "Currency", value = "Taka", onClick = { clicks++ }, enabled = false) }
        rule.onNodeWithTag(CHEVRON_TEST_TAG, useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Currency").assert(SemanticsMatcher.keyNotDefined(SemanticsActions.OnClick))
    }

    @Test
    fun checkRow_click_callsOnClick() {
        var clicks = 0
        show { CheckRow(text = "Cash", selected = false, onClick = { clicks++ }) }
        rule.onNodeWithText("Cash").performClick()
        assertThat(clicks).isEqualTo(1)
    }

    @Test
    fun confirmDialog_showsTitleMessageAndBothButtons() {
        var confirmed = 0
        var dismissed = 0
        show {
            ConfirmDialog(
                title = "Deactivate this member?",
                message = "They stay in the record.",
                confirmText = "Deactivate",
                onConfirm = { confirmed++ },
                onDismiss = { dismissed++ },
                isDanger = true
            )
        }
        rule.onNodeWithText("Deactivate this member?").assertExists()
        rule.onNodeWithText("They stay in the record.").assertExists()
        rule.onNodeWithText("Deactivate").performClick()
        rule.onNodeWithText("Cancel").performClick()
        assertThat(confirmed).isEqualTo(1)
        assertThat(dismissed).isEqualTo(1)
    }

    @Test
    fun confirmDialog_busy_disablesBothButtons() {
        show {
            ConfirmDialog(
                title = "Sign out?",
                message = "You can sign in again any time.",
                confirmText = "Sign out",
                onConfirm = {},
                onDismiss = {},
                isBusy = true
            )
        }
        rule.onNodeWithText("Sign out").assertIsNotEnabled()
        rule.onNodeWithText("Cancel").assertIsNotEnabled()
    }

    @Test
    fun searchField_cancel_callsOnCancel() {
        var cancels = 0
        var query = ""
        show { SearchField(query = "", onQueryChange = { query = it }, onCancel = { cancels++ }) }
        rule.onNodeWithText("Cancel").assertIsEnabled().performClick()
        assertThat(cancels).isEqualTo(1)
        assertThat(query).isEmpty()
    }
}
