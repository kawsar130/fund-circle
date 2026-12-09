package com.fundcircle.app.presentation.components

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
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
class ChoiceSheetTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val events = mutableListOf<String>()

    private fun show(choices: List<String> = listOf("System", "Light", "Dark"), selected: String? = "Light", detail: ((String) -> String?)? = null, empty: String? = null, asActions: Boolean = false) {
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                ChoiceSheetContent(
                    title = "Appearance",
                    choices = choices,
                    label = { it },
                    selected = selected,
                    onChoose = { events += "choose:$it" },
                    onDismiss = { events += "dismiss" },
                    detail = detail,
                    emptyText = empty,
                    asActions = asActions
                )
            }
        }
    }

    @Test
    fun choosing_callsOnChooseThenOnDismiss() {
        show()
        rule.onNodeWithText("Dark").performClick()
        assertThat(events).containsExactly("choose:Dark", "dismiss").inOrder()
    }

    @Test
    fun selected_isChecked() {
        show()
        rule.onNodeWithText("Light").assertIsSelected()
        rule.onNodeWithText("Dark").assertIsNotSelected()
    }

    @Test
    fun detail_isShownUnderTheLabel() {
        show(choices = listOf("Nasrin Akter"), selected = null, detail = { "na@x.com" })
        val name = rule.onNodeWithText("Nasrin Akter", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val email = rule.onNodeWithText("na@x.com", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertThat(email.top).isAtLeast(name.bottom)
    }

    @Test
    fun empty_showsEmptyText() {
        show(choices = emptyList(), selected = null, empty = "No one else can take over yet")
        rule.onNodeWithText("No one else can take over yet").assertExists()
    }

    @Test
    fun choiceSheet_back_closes() {
        show()
        rule.activity.onBackPressedDispatcher.onBackPressed()
        rule.waitForIdle()
        assertThat(events).containsExactly("dismiss")
    }

    @Test
    fun primaryButton_drawsLeadingBeforeText() {
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                PrimaryButton(text = "Continue with Google", onClick = {}, leading = { Box(Modifier.size(20.dp).testTag("mark")) })
            }
        }
        val mark = rule.onNodeWithTag("mark", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val text = rule.onNodeWithText("Continue with Google", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertThat(mark.right).isAtMost(text.left)
    }

    @Test
    fun actionList_rowsAreButtons_notRadioButtons() {
        show(choices = listOf("Nasrin Akter", "Karim Mia"), selected = null, asActions = true)

        rule.onNodeWithText("Nasrin Akter").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
        rule.onNodeWithText("Nasrin Akter").assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
    }
}
