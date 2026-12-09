package com.fundcircle.app.presentation.screens.yourcircles

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.foundation.layout.height
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.fundcircle.app.R
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Your circles as it renders for a given state (spec 6.2). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class YourCirclesScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val actions = mutableListOf<YourCirclesUiAction>()

    private val managed = CircleListItem("c1", "Uttara land fund", memberCount = 1, isManagedByMe = true, isLocked = false, balance = "৳86,500")
    private val joinedLocked = CircleListItem("c2", "Apex Capital", memberCount = 2, isManagedByMe = false, isLocked = true, balance = "৳250,009")

    private fun state(circles: List<CircleListItem> = listOf(managed, joinedLocked), total: Int = circles.size, sheet: Boolean = false) =
        YourCirclesUiState(isLoading = false, circles = circles, totalCircleCount = total, accountEmail = "ka@example.com", showAccountSheet = sheet)

    private fun show(state: YourCirclesUiState) {
        rule.setContent { FundCircleTheme(darkTheme = false) { YourCirclesScreen(state = state, onAction = { actions += it }) } }
    }

    @Test
    fun rows_showNameDetailAndBalance() {
        show(state())
        rule.onNodeWithText("Your circles").assertExists()
        rule.onNodeWithText("1 member, you manage it", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("2 members, locked", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("৳250,009", useUnmergedTree = true).assertExists()
    }

    @Test
    fun tappingACircle_selectsIt() {
        show(state())
        rule.onNodeWithText("Apex Capital", substring = true).performClick()
        assertThat(actions).contains(YourCirclesUiAction.CircleSelected("c2"))
    }

    @Test
    fun newCircle_showsUnderFive() {
        show(state())
        rule.onNodeWithText("New circle").performClick()
        assertThat(actions).contains(YourCirclesUiAction.CreateCircleClicked)
        rule.onAllNodesWithText("You can be in up to five circles.").assertCountEquals(0)
    }

    @Test
    fun newCircle_hiddenAtFive_withLimitLine() {
        show(state(total = 5))
        rule.onAllNodesWithText("New circle").assertCountEquals(0)
        rule.onNodeWithText("You can be in up to five circles.").assertExists()
    }

    @Test
    fun emptyList_showsEmptyState() {
        show(state(circles = emptyList()))
        rule.onNodeWithText("No circles yet").assertExists()
        rule.onNodeWithText("New circle").performClick()
        assertThat(actions).contains(YourCirclesUiAction.CreateCircleClicked)
    }

    @Test
    fun account_opensSheet_whoseSignOutAsksForConfirmation() {
        show(state())
        rule.onNodeWithContentDescription("Account").performClick()
        assertThat(actions).contains(YourCirclesUiAction.OpenAccount)
    }

    @Test
    fun accountSheet_showsEmail_andSignOut() {
        show(state(sheet = true))
        rule.onNodeWithText("ka@example.com").assertExists()
        rule.onNodeWithText("Sign out").performClick()
        assertThat(actions).contains(YourCirclesUiAction.SignOutClicked)
    }

    @Test
    fun noOldChrome() {
        show(state())
        listOf("ADMIN", "STAKEHOLDER", "LIVE", "CIRCLES I MANAGE", "SIGNED IN", "Create New Fund Circle").forEach {
            rule.onAllNodesWithText(it, substring = true).assertCountEquals(0)
        }
    }

    @Test
    fun topBar_staysOnScreen_whenTheListScrolls() {
        val many = (1..5).map { managed.copy(id = "c$it", name = "Circle $it") }
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.height(400.dp)) {
                    YourCirclesScreen(state = state(circles = many, total = 5), onAction = {})
                }
            }
        }
        rule.onNode(hasScrollAction()).performScrollToNode(hasText("You can be in up to five circles."))
        rule.onNodeWithText("Your circles").assertIsDisplayed()
    }

    @Test
    fun loading_isQuiet_noSpinner() {
        // Spec 10: quiet loading, not a spinner in the middle of the screen.
        show(YourCirclesUiState(isLoading = true))
        rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertCountEquals(0)
    }

    @Test
    fun accountSheet_hasDeleteAccount_belowSignOut() {
        show(state(sheet = true))

        val signOut = rule.onNodeWithText("Sign out").fetchSemanticsNode().boundsInRoot
        val delete = rule.onNodeWithText("Delete account").fetchSemanticsNode().boundsInRoot
        assertThat(delete.top).isAtLeast(signOut.bottom)
    }

    @Test
    fun unsyncedWarning_offersSignOutAnyway_orCancel() {
        show(state().copy(showUnsyncedWarning = true))

        rule.onNodeWithText("Sign out before your changes sync?").assertExists()
        rule.onNodeWithText("Sign out anyway").performClick()
        rule.onNodeWithText("Cancel").performClick()

        assertThat(actions).containsExactly(YourCirclesUiAction.SignOutAnyway, YourCirclesUiAction.DismissSignOut).inOrder()
    }

    @Test
    fun deleteAccount_sendsTheAction() {
        show(state(sheet = true))

        rule.onNodeWithText("Delete account").performClick()

        assertThat(actions).contains(YourCirclesUiAction.DeleteAccountClicked)
    }

    @Test
    fun accountSheet_hasPrivacyPolicy_aboveSignOut() {
        show(state(sheet = true))

        val privacy = rule.onNodeWithText("Privacy policy").fetchSemanticsNode().boundsInRoot
        val signOut = rule.onNodeWithText("Sign out").fetchSemanticsNode().boundsInRoot
        assertThat(privacy.bottom).isAtMost(signOut.top)
    }

    @Test
    fun privacyPolicy_opensTheHostedPolicy() {
        show(state(sheet = true))

        rule.onNodeWithText("Privacy policy").performClick()

        // The sheet is its own window with the platform's link handler, so check the intent it starts.
        val started = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
        assertThat(started.action).isEqualTo(Intent.ACTION_VIEW)
        assertThat(started.data).isEqualTo(Uri.parse("https://fund-circle-app.web.app/privacy"))
        assertThat(actions).isEmpty()
    }

    @Test
    fun privacyPolicy_withNoBrowser_doesNotCrash() {
        // Starting an activity nothing can handle now throws, as it does on a phone with no browser.
        shadowOf(RuntimeEnvironment.getApplication()).checkActivities(true)
        show(state(sheet = true))

        rule.onNodeWithText("Privacy policy").performClick()

        rule.onNodeWithText("Privacy policy").assertIsDisplayed()
    }

    // TalkBack says what the tap does, since it leaves the app for the browser.
    @Test
    fun privacyPolicy_tellsTalkBackItOpensTheBrowser() {
        show(state(sheet = true))

        val node = rule.onNodeWithText("Privacy policy").fetchSemanticsNode()
        assertThat(node.config[SemanticsActions.OnClick].label).isEqualTo("Open in browser")
    }
}
