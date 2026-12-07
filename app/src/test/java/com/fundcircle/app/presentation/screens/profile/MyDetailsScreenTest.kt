package com.fundcircle.app.presentation.screens.profile

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.security.PrivacyMaskUtils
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
class MyDetailsScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val actions = mutableListOf<ProfileEditUiAction>()
    private val nid = "1988269201500"
    private val snapshot = DetailsSnapshot(nid, "Nasrin Akter", "01812345678", "Spouse")
    private val state = ProfileEditUiState(
        isLoading = false, fundId = "f1", memberDocId = "u1", name = "Rahim Uddin", phone = "01722222222",
        nidNumber = nid, nomineeName = "Nasrin Akter", nomineePhone = "01812345678", nomineeRelation = "Spouse", loaded = snapshot
    )

    private fun show(s: ProfileEditUiState = state) {
        rule.setContent { FundCircleTheme(darkTheme = false) { MyDetailsScreen(state = s, onAction = { actions += it }) } }
    }

    private fun text(id: Int) = rule.activity.getString(id)

    private fun allText(): List<String> {
        val texts = mutableListOf<String>()
        fun walk(node: SemanticsNode) {
            node.config.getOrNull(SemanticsProperties.Text)?.forEach { texts += it.text }
            node.config.getOrNull(SemanticsProperties.EditableText)?.let { texts += it.text }
            node.children.forEach(::walk)
        }
        walk(rule.onRoot(useUnmergedTree = true).fetchSemanticsNode())
        return texts
    }

    @Test
    fun showsAboutYouAndNomineePanels_withTheSentence() {
        show()
        listOf(R.string.my_details_title, R.string.my_details_about_you, R.string.my_details_nominee, R.string.my_details_privacy,
            R.string.my_details_relationship).forEach { rule.onNodeWithText(text(it)).assertExists() }
        rule.onNodeWithText("Rahim Uddin").assertExists()
        rule.onNodeWithText("01722222222").assertExists()
    }

    @Test
    fun nameAndPhone_haveNoChevronAndCannotBeEdited() {
        show()
        val nameRow = rule.onNodeWithText("Rahim Uddin").fetchSemanticsNode()
        assertThat(nameRow.config.getOrNull(SemanticsActions.OnClick)).isNull()
        assertThat(nameRow.config.getOrNull(SemanticsActions.SetText)).isNull()
    }

    @Test
    fun nid_neverRenderedInFull() {
        show()
        assertThat(allText().none { it.contains(nid) }).isTrue()
        rule.onNodeWithText(PrivacyMaskUtils.maskNid(nid)).assertExists()
    }

    @Test
    fun nidRow_opensTheSheet() {
        show()
        rule.onNodeWithText(PrivacyMaskUtils.maskNid(nid)).performClick()
        assertThat(actions).contains(ProfileEditUiAction.OpenNidSheet)
    }

    @Test
    fun save_disabledUntilChanged() {
        show()
        rule.onNodeWithText(text(R.string.my_details_save)).assertIsNotEnabled()
    }

    @Test
    fun save_enabledWhenChanged() {
        show(state.copy(nomineeName = "Nasrin Begum"))
        rule.onNodeWithText(text(R.string.my_details_save)).assertIsEnabled().performClick()
        assertThat(actions).contains(ProfileEditUiAction.Save)
    }

    @Test
    fun relationshipRow_opensChoices() {
        show()
        rule.onNodeWithText(text(R.string.my_details_relationship)).performClick()
        assertThat(actions).contains(ProfileEditUiAction.OpenRelationSheet)
    }

    @Test
    fun errors_showInTheirRows() {
        show(state.copy(nomineePhoneError = UiText.StringResource(R.string.my_details_error_nominee_phone),
            nomineeRelationError = UiText.StringResource(R.string.my_details_error_relationship)))
        rule.onNodeWithText(text(R.string.my_details_error_nominee_phone)).assertExists()
        // A FieldRow's error lives on the row (read once by TalkBack), not as a separate text node.
        rule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Error, text(R.string.my_details_error_relationship))).assertExists()
    }

    @Test
    fun loadError_showsTryAgain() {
        show(ProfileEditUiState(isLoading = false, loadError = UiText.StringResource(R.string.my_details_error_loading)))
        rule.onNodeWithText(text(R.string.common_try_again)).performClick()
        assertThat(actions).contains(ProfileEditUiAction.Retry)
    }

    @Test
    fun nominee_rowsInSpecOrder_nameRelationshipPhone() {
        show()
        val name = rule.onNodeWithText("Nasrin Akter").fetchSemanticsNode().boundsInRoot.top
        val relation = rule.onNodeWithText(text(R.string.my_details_relationship)).fetchSemanticsNode().boundsInRoot.top
        val phone = rule.onNodeWithText("01812345678").fetchSemanticsNode().boundsInRoot.top
        assertThat(listOf(name, relation, phone)).isInOrder()
    }

    private fun input(label: String) = rule.onNode(hasSetTextAction() and hasContentDescription(label))

    @Test
    fun openingRelationship_takesFocusOffTheNomineeName_soTheKeyboardDoesNotReturn() {
        show()
        input(text(R.string.my_details_name)).performClick()
        input(text(R.string.my_details_name)).assertIsFocused()

        rule.onNodeWithText(text(R.string.my_details_relationship)).performClick()

        input(text(R.string.my_details_name)).assertIsNotFocused()
        assertThat(actions).contains(ProfileEditUiAction.OpenRelationSheet)
    }
}
