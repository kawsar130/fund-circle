package com.fundcircle.app.presentation.screens.account

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleInDeletion
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.DeletionCase
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class DeleteAccountScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val actions = mutableListOf<DeleteAccountUiAction>()
    private fun text(id: Int, vararg args: Any) = rule.activity.getString(id, *args)

    private fun circle(id: String) = FundCircle(id, id, null, Currency.BDT, "me", "me@x.com", listOf("me@x.com"), 1, 0L, 0L, 0L, false, 1L)
    private val nasrin = CircleMember("n", "FC-n", "n@x.com", "Nasrin Akter", role = MemberRole.MEMBER, status = MemberStatus.ACTIVE,
        totalContributed = 0L, joinedAt = 1L, lastActiveAt = 1L)
    private val plan = listOf(
        CircleInDeletion(circle("Land fund"), DeletionCase.ONLY_YOURS, null),
        CircleInDeletion(circle("Family pot"), DeletionCase.HAND_OVER, null, candidates = listOf(nasrin)),
        CircleInDeletion(circle("Old club"), DeletionCase.LAST_ONE, null),
        CircleInDeletion(circle("Office"), DeletionCase.LEAVE, null)
    )

    private fun show(state: DeleteAccountUiState) {
        rule.setContent { FundCircleTheme(darkTheme = false) { DeleteAccountScreen(state = state, onAction = { actions += it }) } }
    }

    private val loaded = DeleteAccountUiState(isLoading = false, circles = plan)

    @Test
    fun eachCase_readsItsLine() {
        show(loaded.copy(chosenAdmins = mapOf("Family pot" to nasrin)))

        listOf(
            text(R.string.delete_account_case_only_yours),
            text(R.string.delete_account_case_hand_over, "Nasrin Akter"),
            text(R.string.delete_account_case_last_one),
            text(R.string.delete_account_case_leave)
        ).forEach { rule.onNodeWithText(it).performScrollTo().assertExists() }
    }

    @Test
    fun aCircleWithNoNewAdminYet_saysToChooseOne() {
        show(loaded)

        rule.onNodeWithText(text(R.string.delete_account_case_hand_over_unchosen)).performScrollTo().assertExists()
    }

    @Test
    fun newAdminRow_opensTheMemberChoices() {
        show(loaded)

        rule.onNode(hasText("Family pot") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performScrollTo().performClick()

        assertThat(actions).contains(DeleteAccountUiAction.PickAdmin("Family pot"))
    }

    @Test
    fun confirmDialog_namesItCantBeUndone() {
        show(loaded.copy(showConfirm = true))

        rule.onNode(hasText(text(R.string.delete_account_confirm_title)) and hasAnyAncestor(isDialog())).assertExists()
        rule.onNode(hasText(text(R.string.delete_account_confirm_body)) and hasAnyAncestor(isDialog())).assertExists()
        rule.onNode(hasText(text(R.string.delete_account_confirm_action)) and hasAnyAncestor(isDialog())).performClick()
        assertThat(actions).contains(DeleteAccountUiAction.ConfirmClicked)
    }

    @Test
    fun deleteButton_isAtLeast48dp_andSendsDelete() {
        show(loaded.copy(chosenAdmins = mapOf("Family pot" to nasrin)))

        rule.onNodeWithText(text(R.string.delete_account_button)).performScrollTo()
            .assertHeightIsAtLeast(48.dp).performClick()

        assertThat(actions).contains(DeleteAccountUiAction.DeleteClicked)
    }

    @Test
    fun deleteButton_isOff_untilANewAdminIsChosen() {
        show(loaded)

        rule.onNodeWithText(text(R.string.delete_account_button)).performScrollTo()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Disabled))
    }

    @Test
    fun failure_showsTheTryAgainLine() {
        show(loaded.copy(error = UiText.StringResource(R.string.delete_account_failed)))

        rule.onNodeWithText(text(R.string.delete_account_failed)).performScrollTo().assertExists()
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    fun aLongCircleName_atLargeText_stillShowsWhatHappens() {
        val long = "A circle name that is fifty characters long, ok!!"
        show(DeleteAccountUiState(isLoading = false, circles = listOf(
            CircleInDeletion(circle(long), DeletionCase.LAST_ONE, null),
            CircleInDeletion(circle("x$long".take(50)), DeletionCase.HAND_OVER, null, candidates = listOf(nasrin))
        )))

        // The texts themselves, not their merged rows: each must get room enough to read.
        // (Before the two-line rows the explanation got 0dp beside a long name.)
        listOf(text(R.string.delete_account_case_last_one) to 120.dp, text(R.string.delete_account_choose) to 48.dp).forEach { (line, least) ->
            rule.onNodeWithText(line, useUnmergedTree = true).performScrollTo()
            val width = rule.onNodeWithText(line, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.width
            assertThat(with(rule.density) { width.toDp() }).isAtLeast(least)
        }
    }

    @Test
    fun theNewAdminRow_namesWhoWasChosen() {
        show(loaded.copy(chosenAdmins = mapOf("Family pot" to nasrin)))

        rule.onNode(hasText("Family pot") and hasText("Nasrin Akter") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .performScrollTo().assertExists()
    }

    // Back is held only while deleting; otherwise the system's (predictive) Back leaves the screen.
    @Test
    fun systemBack_isHeldOnlyWhileDeleting() {
        var state by mutableStateOf(DeleteAccountUiState(isLoading = false, circles = plan))
        rule.setContent { FundCircleTheme(darkTheme = false) { DeleteAccountScreen(state = state, onAction = { actions += it }) } }
        rule.waitForIdle()
        assertThat(rule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isFalse()

        state = state.copy(isDeleting = true)
        rule.waitForIdle()
        assertThat(rule.activity.onBackPressedDispatcher.hasEnabledCallbacks()).isTrue()
    }

    @Test
    fun theBackButton_isOffWhileDeleting() {
        show(DeleteAccountUiState(isLoading = false, circles = plan, isDeleting = true))

        rule.onNodeWithContentDescription(text(R.string.common_back)).assertIsNotEnabled()
    }

    @Test
    fun sectionLabels_areHeadingsForTalkBack() {
        show(DeleteAccountUiState(isLoading = false, circles = plan))

        rule.onNodeWithText(text(R.string.delete_account_new_admins), useUnmergedTree = true)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
        rule.onNodeWithText(text(R.string.delete_account_circles), useUnmergedTree = true)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }
}
