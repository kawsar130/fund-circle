package com.fundcircle.app.presentation.screens.members

import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.assertIsFocused
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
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
class AddMemberSheetTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val actions = mutableListOf<AddMemberUiAction>()
    private var cancels = 0

    private fun show(state: AddMemberUiState = AddMemberUiState(fundId = "f1")) {
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                AddMemberContent(state = state, onAction = { actions += it }, onCancel = { cancels++ })
            }
        }
    }

    private fun text(id: Int) = rule.activity.getString(id)

    /** The title says "Add member" too; the button is the one that can be tapped. */
    private fun button() = rule.onNode(hasText(text(R.string.add_member_button)) and hasClickAction())

    @Test
    fun showsThreeRowsAndTheButton() {
        show()
        rule.onNodeWithText(text(R.string.add_member_name)).assertExists()
        rule.onNodeWithText(text(R.string.add_member_gmail)).assertExists()
        rule.onNodeWithText(text(R.string.add_member_phone)).assertExists()
        button().performClick()
        assertThat(actions).contains(AddMemberUiAction.Submit)
        rule.onAllNodesWithText("*", substring = true).assertCountEquals(0)
    }

    @Test
    fun gmailHint_showsOnlyWhileFocused() {
        show()
        rule.onNodeWithText(text(R.string.add_member_gmail_hint)).assertDoesNotExist()
        rule.onNodeWithContentDescription(text(R.string.add_member_gmail)).performClick()
        rule.onNodeWithText(text(R.string.add_member_gmail_hint)).assertExists()
        rule.onNodeWithContentDescription(text(R.string.add_member_name)).performClick()
        rule.onNodeWithText(text(R.string.add_member_gmail_hint)).assertDoesNotExist()
    }

    @Test
    fun errors_showInTheirRows() {
        show(
            AddMemberUiState(
                nameError = UiText.StringResource(R.string.add_member_error_name),
                emailError = UiText.StringResource(R.string.add_member_error_duplicate),
                generalError = UiText.StringResource(R.string.new_entry_error_save)
            )
        )
        rule.onNodeWithText(text(R.string.add_member_error_name)).assertExists()
        rule.onNodeWithText(text(R.string.add_member_error_duplicate)).assertExists()
        rule.onNodeWithText(text(R.string.new_entry_error_save)).assertExists()
    }

    @Test
    fun cannotDismissWhileAdding() {
        show(AddMemberUiState(isSubmitting = true))
        button().assertIsNotEnabled()
        rule.onNodeWithText(text(R.string.common_cancel)).assertIsNotEnabled()
    }

    @Test
    fun next_onName_movesToGmail() {
        show()
        rule.onNodeWithContentDescription(text(R.string.add_member_name)).performClick().performImeAction()
        rule.onNodeWithContentDescription(text(R.string.add_member_gmail)).assertIsFocused()
    }

    @Test
    fun back_closesTheSheet() {
        show()
        rule.activity.onBackPressedDispatcher.onBackPressed()
        rule.waitForIdle()
        assertThat(cancels).isEqualTo(1)
    }

    @Test
    fun back_whileAdding_doesNothing() {
        show(AddMemberUiState(isSubmitting = true))
        rule.activity.onBackPressedDispatcher.onBackPressed()
        rule.waitForIdle()
        assertThat(cancels).isEqualTo(0)
    }
}
