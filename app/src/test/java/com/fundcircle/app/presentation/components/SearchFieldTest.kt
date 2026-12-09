package com.fundcircle.app.presentation.components

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The search top bar: typing filters at once, the ViewModel can clear it, and Search only hides the keyboard. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SearchFieldTest {

    @get:Rule
    val rule = createComposeRule()

    private var query by mutableStateOf("")
    private val sent = mutableListOf<String>()
    private var cancelled = 0
    private var keyboardHidden = 0

    private val keyboard = object : SoftwareKeyboardController {
        override fun show() {}
        override fun hide() { keyboardHidden++ }
    }

    private fun show() {
        rule.setContent {
            CompositionLocalProvider(LocalSoftwareKeyboardController provides keyboard) {
                FundCircleTheme(darkTheme = false) {
                    SearchField(query = query, onQueryChange = { sent += it; query = it }, onCancel = { cancelled++ })
                }
            }
        }
    }

    private fun field() = rule.onNode(hasSetTextAction() and hasContentDescription("Search"))

    @Test
    fun takesFocus_andShowsThePlaceholder() {
        show()
        rule.waitForIdle()

        field().assertIsFocused()
        rule.onNodeWithText("Search", useUnmergedTree = true).assertExists()
    }

    @Test
    fun typing_sendsEachQuery_andHidesThePlaceholder() {
        show()

        field().performTextInput("rent")
        rule.waitForIdle()

        assertThat(sent).containsExactly("rent")
        assertThat(query).isEqualTo("rent")
        rule.onNodeWithText("Search", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun clearedByTheViewModel_emptiesTheField_withoutSendingItBack() {
        show()
        field().performTextInput("rent")
        rule.waitForIdle()

        // Clear filters empties the query while search stays open.
        query = ""
        rule.waitForIdle()

        field().assert(SemanticsMatcher.expectValue(SemanticsProperties.EditableText, AnnotatedString("")))
        rule.onNodeWithText("Search", useUnmergedTree = true).assertExists()
        assertThat(sent).containsExactly("rent")
    }

    @Test
    fun searchKey_onlyHidesTheKeyboard() {
        show()
        field().performTextInput("rent")

        field().performImeAction()

        assertThat(keyboardHidden).isEqualTo(1)
        assertThat(query).isEqualTo("rent")
        assertThat(cancelled).isEqualTo(0)
    }

    @Test
    fun cancel_callsOnCancel() {
        show()
        rule.onNodeWithText("Cancel").performClick()
        assertThat(cancelled).isEqualTo(1)
    }
}
