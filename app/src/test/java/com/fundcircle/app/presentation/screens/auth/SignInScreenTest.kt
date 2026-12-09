package com.fundcircle.app.presentation.screens.auth

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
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
class SignInScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private var taps = 0

    private fun show(state: AuthUiState = AuthUiState()) {
        rule.setContent { FundCircleTheme(darkTheme = false) { SignInContent(state = state, onSignIn = { taps++ }) } }
    }

    private fun text(id: Int) = rule.activity.getString(id)

    /** Every piece of text on screen, in order. */
    private fun allText(): List<String> {
        val texts = mutableListOf<String>()
        fun walk(node: androidx.compose.ui.semantics.SemanticsNode) {
            node.config.getOrNull(SemanticsProperties.Text)?.forEach { texts += it.text }
            node.children.forEach(::walk)
        }
        walk(rule.onRoot(useUnmergedTree = true).fetchSemanticsNode())
        return texts
    }

    @Test
    fun shows_appName_sentence_andGoogleButton_only() {
        show()
        assertThat(allText()).containsExactly(
            text(R.string.app_name), text(R.string.sign_in_sentence), text(R.string.sign_in_google)
        ).inOrder()
    }

    @Test
    fun tap_sendsSignIn() {
        show()
        rule.onNodeWithText(text(R.string.sign_in_google)).performClick()
        assertThat(taps).isEqualTo(1)
    }

    @Test
    fun signingIn_disablesButton_andSaysSigningIn() {
        show(AuthUiState(isLoading = true))
        rule.onNodeWithText(text(R.string.sign_in_signing_in)).assertIsNotEnabled()
        rule.onNodeWithText(text(R.string.sign_in_google)).assertDoesNotExist()
    }

    @Test
    fun error_showsUnderTheButton() {
        show(AuthUiState(errorMessage = UiText.StringResource(R.string.error_no_connection)))
        val button = rule.onNodeWithText(text(R.string.sign_in_google)).fetchSemanticsNode().boundsInRoot
        val error = rule.onNodeWithText(text(R.string.error_no_connection)).fetchSemanticsNode().boundsInRoot
        assertThat(error.top).isAtLeast(button.bottom)
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    fun aLongError_atLargeText_isShownInFull() {
        val long = "Couldn't reach the server. Check your connection and try again in a moment."
        show(AuthUiState(errorMessage = UiText.DynamicString(long)))

        val results = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText(long).fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action!!(results)
        assertThat(results.single().didOverflowHeight).isFalse()
    }

    @Test
    fun signIn_afterDeletion_saysYourAccountWasDeleted() {
        rule.setContent { FundCircleTheme(darkTheme = false) { SignInContent(state = AuthUiState(), onSignIn = {}, accountDeleted = true) } }

        rule.onNodeWithText(text(R.string.sign_in_account_deleted)).assertExists()
    }

    @Test
    fun signIn_normally_saysNothingExtra() {
        show()

        rule.onAllNodesWithText(text(R.string.sign_in_account_deleted)).assertCountEquals(0)
    }

    // The longest message (no account found or no connection) runs to three lines; the button must
    // not jump up when it appears.
    @Test
    fun theButtonStaysPut_whenTheLongestMessageAppears() {
        var state by mutableStateOf(AuthUiState())
        rule.setContent { FundCircleTheme(darkTheme = false) { SignInContent(state = state, onSignIn = {}) } }
        val before = rule.onNodeWithText(text(R.string.sign_in_google)).fetchSemanticsNode().boundsInRoot.top

        state = AuthUiState(errorMessage = UiText.StringResource(R.string.error_no_google_account))
        rule.waitForIdle()
        val after = rule.onNodeWithText(text(R.string.sign_in_google)).fetchSemanticsNode().boundsInRoot.top

        assertThat(after).isEqualTo(before)
    }

    // On a narrow phone (or with Display size set to Large) the longest message runs to four lines.
    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi")
    fun theButtonStaysPut_onANarrowPhone_too() {
        var state by mutableStateOf(AuthUiState())
        rule.setContent { FundCircleTheme(darkTheme = false) { SignInContent(state = state, onSignIn = {}) } }
        val before = rule.onNodeWithText(text(R.string.sign_in_google)).fetchSemanticsNode().boundsInRoot.top

        state = AuthUiState(errorMessage = UiText.StringResource(R.string.error_no_google_account))
        rule.waitForIdle()
        val after = rule.onNodeWithText(text(R.string.sign_in_google)).fetchSemanticsNode().boundsInRoot.top

        assertThat(after).isEqualTo(before)
    }

    @Test
    fun theReservedSpace_isNotReadByTalkBack() {
        show()
        rule.onAllNodesWithText(text(R.string.error_no_google_account)).assertCountEquals(0)
    }
}
