package com.fundcircle.app.presentation.screens.members

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.fundcircle.app.testutil.aCircle
import com.fundcircle.app.testutil.aMember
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
class MembersScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val actions = mutableListOf<MembersRosterUiAction>()

    private fun member(n: Int, name: String, status: MemberStatus = MemberStatus.ACTIVE, role: MemberRole = MemberRole.MEMBER, total: Long = 0L, deposits: Long = 0L) =
        aMember(
            memberDocId = "u$n", memberCode = "FC-00$n", email = "m$n@x.com", name = name, role = role, status = status,
            totalContributed = total, depositCount = deposits, joinedAt = 1L, lastActiveAt = 1L
        )

    private val circle = aCircle(
        id = "f1", name = "Test", description = null, currency = Currency.BDT, adminId = "u1", adminEmail = "m1@x.com",
        memberEmails = emptyList(), memberCount = 3, totalDeposits = 0L, totalExpenses = 0L, recordedBalance = 0L,
        isLocked = false, createdAt = 1L
    )

    private val members = listOf(
        member(1, "Kawsar Ahmed", role = MemberRole.ADMIN, total = 25_000L, deposits = 3L),
        member(2, "Nasrin Akter"),
        member(3, "Karim Mia", status = MemberStatus.LEFT, total = 1_000L, deposits = 1L)
    )

    private fun state(members: List<CircleMember> = this.members, isAdmin: Boolean = true, isLocked: Boolean = false, query: String = "", searching: Boolean = false) =
        MembersRosterUiState(
            isLoading = false, fundId = "f1", circle = circle, members = members, searchQuery = query, isSearchActive = searching,
            selfUid = "u1", selfEmail = "m1@x.com", isAdmin = isAdmin, isLocked = isLocked,
            content = MembersList.build(members, "u1", "m1@x.com", "u1", query)
        )

    private fun show(state: MembersRosterUiState) {
        rule.setContent { FundCircleTheme(darkTheme = false) { MembersRosterScreen(state = state, onAction = { actions += it }) } }
    }

    private fun text(id: Int) = rule.activity.getString(id)

    @Test
    fun rows_showNameLineAndAdmin() {
        show(state())
        rule.onNodeWithText(text(R.string.entry_row_you)).assertExists()
        rule.onNodeWithText("৳25,000 paid in, 3 deposits").assertExists()
        rule.onNodeWithText("Nasrin Akter").assertExists()
        rule.onNodeWithText(text(R.string.common_no_deposits)).assertExists()
        rule.onAllNodesWithText(text(R.string.members_admin)).assertCountEquals(1)
    }

    @Test
    fun noLongerActive_hasItsOwnPanel() {
        show(state())
        val label = rule.onNodeWithText(text(R.string.members_no_longer_active)).fetchSemanticsNode().boundsInRoot.top
        val karim = rule.onNodeWithText("Karim Mia").fetchSemanticsNode().boundsInRoot.top
        val nasrin = rule.onNodeWithText("Nasrin Akter").fetchSemanticsNode().boundsInRoot.top
        assertThat(label).isGreaterThan(nasrin)
        assertThat(karim).isGreaterThan(label)
    }

    @Test
    fun noLongerActive_hiddenWhenEmpty() {
        show(state(members = members.take(2)))
        rule.onNodeWithText(text(R.string.members_no_longer_active)).assertDoesNotExist()
    }

    @Test
    fun search_hiddenAtEightMembers_shownAtNine() {
        val eight = (1..8).map { member(it, "Member $it") }
        show(state(members = eight))
        rule.onNodeWithContentDescription(text(R.string.members_search_cd)).assertDoesNotExist()
    }

    @Test
    fun search_shownAtNine() {
        val nine = (1..9).map { member(it, "Member $it") }
        show(state(members = nine))
        rule.onNodeWithContentDescription(text(R.string.members_search_cd)).performClick()
        assertThat(actions).contains(MembersRosterUiAction.SetSearchActive(true))
    }

    @Test
    fun back_whileSearching_closesSearch() {
        show(state(searching = true))
        rule.activity.onBackPressedDispatcher.onBackPressed()
        rule.waitForIdle()
        assertThat(actions).contains(MembersRosterUiAction.SetSearchActive(false))
        assertThat(actions).doesNotContain(MembersRosterUiAction.NavigateBack)
    }

    @Test
    fun search_noMatch_saysNoMatchingMembers() {
        show(state(query = "zzz", searching = true))
        rule.onNodeWithText(text(R.string.members_no_results_title)).assertExists()
    }

    @Test
    fun loadError_showsTryAgain_andSendsRefresh() {
        show(MembersRosterUiState(isLoading = false, loadError = UiText.StringResource(R.string.members_error_loading)))
        rule.onNodeWithText(text(R.string.members_error_loading)).assertExists()
        rule.onNodeWithText(text(R.string.common_try_again)).performClick()
        assertThat(actions).contains(MembersRosterUiAction.Refresh)
    }

    @Test
    fun addMember_onlyForAdminOfUnlockedCircle() {
        show(state())
        rule.onNodeWithText(text(R.string.members_add)).performClick()
        assertThat(actions).contains(MembersRosterUiAction.OpenAddMemberSheet)
    }

    @Test
    fun addMember_hiddenWhenLocked() {
        show(state(isLocked = true))
        rule.onNodeWithText(text(R.string.members_add)).assertDoesNotExist()
    }

    @Test
    fun addMember_hiddenForMembers() {
        show(state(isAdmin = false))
        rule.onNodeWithText(text(R.string.members_add)).assertDoesNotExist()
    }

    @Test
    fun row_click_opensMember() {
        show(state())
        rule.onNodeWithText("Nasrin Akter").performClick()
        assertThat(actions).contains(MembersRosterUiAction.ClickMember("u2"))
    }

    @Test
    fun memberRow_isAButton() {
        show(state())

        rule.onNodeWithText("Nasrin Akter").assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
    }
}
