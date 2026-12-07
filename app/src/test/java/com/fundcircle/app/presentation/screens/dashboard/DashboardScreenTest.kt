package com.fundcircle.app.presentation.screens.dashboard

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.fundcircle.app.testutil.aCircle
import com.fundcircle.app.testutil.aTransactionItem
import com.google.common.truth.Truth.assertThat
import java.util.Calendar
import java.util.TimeZone
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Home as it renders for a given state (spec 6.3). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class DashboardScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val zone = TimeZone.getDefault()
    private fun at(day: Int, hour: Int = 12): Long =
        Calendar.getInstance(zone).apply { clear(); set(2026, 10, day, hour, 0) }.timeInMillis

    private val now = at(30, 10)   // Monday 30 Nov 2026
    private val thursday = at(26)

    private val circle = aCircle(
        id = "f1", name = "Uttara land fund", description = null, currency = Currency.BDT,
        adminId = "admin", adminEmail = "admin@x.com", memberEmails = emptyList(), memberCount = 5,
        totalDeposits = 95_000L, totalExpenses = 8_500L, recordedBalance = 86_500L, isLocked = false, createdAt = 1L
    )

    private val mine = aTransactionItem(
        id = "d1", fundId = "f1", isExpense = false, title = "Kawsar Ahmed", amount = 5_000L, timestamp = now,
        paymentMethod = PaymentMethod.CASH, isVoid = false, memberEmail = "ka@x.com", createdAt = now
    )
    private val nasrin = aTransactionItem(
        id = "d2", fundId = "f1", isExpense = false, title = "Nasrin Akter", amount = 10_000L, timestamp = at(24),
        paymentMethod = PaymentMethod.BANK_TRANSFER, isVoid = false, memberEmail = "na@x.com", createdAt = at(24)
    )

    private fun state(
        entries: HomeEntries = HomeEntries(earlier = listOf(nasrin)),
        lastVisit: Long? = null,
        isAdmin: Boolean = false,
        circle: FundCircle = this.circle,
        isOffline: Boolean = false
    ) = DashboardUiState(
        isLoading = false, circle = circle, entries = entries, lastVisit = lastVisit,
        membersLine = MembersLineContent(listOf("NA", "RU", "TH", "FI"), count = 5),
        selfEmail = "ka@x.com", isOffline = isOffline, isAdmin = isAdmin, now = now
    )

    private val actions = mutableListOf<DashboardUiAction>()

    private fun show(state: DashboardUiState) {
        rule.setContent { FundCircleTheme(darkTheme = false) { DashboardScreen(state = state, onAction = { actions += it }) } }
    }

    @Test
    fun balanceAndSummary_comeFromTheCircle() {
        show(state())
        rule.onNodeWithText("86,500", substring = true).assertExists()
        rule.onNodeWithText("৳95,000 paid in, ৳8,500 spent").assertExists()
    }

    @Test
    fun newEntries_appearUnderTheSinceLabel_thenEarlier() {
        show(state(entries = HomeEntries(sinceLastVisit = listOf(mine), earlier = listOf(nasrin)), lastVisit = thursday))

        val since = rule.onNodeWithText("Since Thursday").fetchSemanticsNode().boundsInRoot
        val you = rule.onNodeWithText("You", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val earlier = rule.onNodeWithText("Earlier").fetchSemanticsNode().boundsInRoot
        val other = rule.onNodeWithText("Nasrin Akter", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertThat(since.top).isLessThan(you.top)
        assertThat(you.top).isLessThan(earlier.top)
        assertThat(earlier.top).isLessThan(other.top)
        rule.onNodeWithText("Today, cash", useUnmergedTree = true).assertExists()
    }

    @Test
    fun withoutNewEntries_showsOneRecentPanel() {
        show(state())
        rule.onNodeWithText("Recent").assertExists()
        rule.onAllNodesWithText("Earlier").assertCountEquals(0)
        rule.onAllNodesWithText("Since", substring = true).assertCountEquals(0)
        rule.onNodeWithText("All activity").assertExists()
    }

    @Test
    fun moreNewThanShown_offersSeeAllInActivity() {
        show(state(entries = HomeEntries(sinceLastVisit = listOf(mine), hasMoreSinceLastVisit = true), lastVisit = thursday))
        rule.onNodeWithText("See all in Activity").performScrollTo().performClick()
        assertThat(actions).contains(DashboardUiAction.OpenAllActivity)
    }

    @Test
    fun addEntry_showsForAdminOfUnlockedCircle_only() {
        show(state(isAdmin = true))
        rule.onNodeWithText("Add entry").assertExists()
    }

    @Test
    fun addEntry_hiddenForMembers() {
        show(state(isAdmin = false))
        rule.onAllNodesWithText("Add entry").assertCountEquals(0)
    }

    @Test
    fun addEntry_hiddenWhenLocked_withStatusLine() {
        show(state(isAdmin = true, circle = circle.copy(isLocked = true)))
        rule.onAllNodesWithText("Add entry").assertCountEquals(0)
        rule.onNodeWithText("This circle is locked. No new entries.").assertExists()
    }

    @Test
    fun offline_showsStatusLine() {
        show(state(isOffline = true))
        rule.onNodeWithText("Offline. Showing saved data.").assertExists()
    }

    @Test
    fun emptyCircle_showsEmptyState_withActionForAdmin() {
        show(state(entries = HomeEntries(), isAdmin = true))
        rule.onNodeWithText("No entries yet").assertExists()
        // One way to add, not two: the floating button hides while the empty state offers it.
        rule.onAllNodesWithText("Add entry").assertCountEquals(0)
        rule.onNodeWithText("Add the first entry").performClick()
        assertThat(actions).contains(DashboardUiAction.AddEntry)
    }

    @Test
    fun emptyCircle_forMember_hasNoAction() {
        show(state(entries = HomeEntries(), isAdmin = false))
        rule.onNodeWithText("Entries appear here once the admin adds them.").assertExists()
        rule.onAllNodesWithText("Add the first entry").assertCountEquals(0)
    }

    @Test
    fun tapTargets_sendTheirActions() {
        show(state(entries = HomeEntries(sinceLastVisit = listOf(mine), earlier = listOf(nasrin)), lastVisit = thursday))

        rule.onNodeWithText("5 members", substring = true).performClick()
        rule.onNodeWithContentDescription("Your circles").performClick()
        rule.onNodeWithContentDescription("Circle settings").performClick()
        rule.onNodeWithText("Nasrin Akter", substring = true).performScrollTo().performClick()

        assertThat(actions).containsAtLeast(
            DashboardUiAction.OpenMembers,
            DashboardUiAction.GoBack,
            DashboardUiAction.OpenSettings,
            DashboardUiAction.OpenEntry(txId = "d2", isExpense = false)
        ).inOrder()
    }

    @Test
    fun noOldChrome() {
        show(state(isAdmin = true))
        listOf("LIVE", "RECORDED POOL BALANCE", "Record Transaction", "Recent Transactions", "Active Circle").forEach {
            rule.onAllNodesWithText(it, substring = true, ignoreCase = false).assertCountEquals(0)
        }
        rule.onAllNodesWithContentDescription("Notifications").assertCountEquals(0)
        rule.onAllNodes(hasContentDescription("Circle balance is live and synchronized")).assertCountEquals(0)
    }

    @Test
    fun negativeBalance_readsWithAMinusBeforeTheSymbol() {
        show(state(circle = circle.copy(recordedBalance = -500L)))
        rule.onNodeWithText("\u2212৳", substring = true).assertExists()
        rule.onAllNodesWithText("৳-", substring = true).assertCountEquals(0)
    }

    @Test
    fun errorAfterLoad_staysVisible_andOffersTryAgain() {
        show(state().copy(errorMessage = com.fundcircle.app.core.common.UiText.DynamicString("Could not reach the server")))
        rule.onNodeWithText("86,500", substring = true).assertExists()
        rule.onNodeWithText("Could not reach the server").assertExists()
        rule.onNodeWithText("Try again").performClick()
        assertThat(actions).contains(DashboardUiAction.Refresh)
    }

    @Test
    fun lockedEmptyCircle_doesNotTellTheAdminToRecord() {
        show(state(entries = HomeEntries(), isAdmin = true, circle = circle.copy(isLocked = true)))
        rule.onAllNodesWithText("Record the first deposit or expense.").assertCountEquals(0)
        rule.onNodeWithText("Nothing was recorded before the circle was locked.").assertExists()
    }

    @Test
    fun allNewAndMoreHidden_showsOneLinkToActivity() {
        show(state(entries = HomeEntries(sinceLastVisit = listOf(mine), hasMoreSinceLastVisit = true), lastVisit = thursday))
        rule.onAllNodesWithText("See all in Activity").assertCountEquals(1)
        rule.onAllNodesWithText("All activity").assertCountEquals(0)
        rule.onAllNodesWithText("Earlier").assertCountEquals(0)
    }

    @Test
    fun allNew_noneHidden_endsTheSincePanelWithAllActivity() {
        show(state(entries = HomeEntries(sinceLastVisit = listOf(mine)), lastVisit = thursday))
        rule.onAllNodesWithText("All activity").assertCountEquals(1)
        rule.onAllNodesWithText("Earlier").assertCountEquals(0)
    }

    @Test
    fun topBar_staysOnScreen_whenTheListScrolls() {
        val many = (1..15).map { nasrin.copy(id = "d$it") }
        show(state(entries = HomeEntries(earlier = many)))

        rule.onNodeWithText("All activity").performScrollTo()

        rule.onNodeWithContentDescription("Your circles").assertIsDisplayed()
        rule.onNodeWithText("Uttara land fund").assertIsDisplayed()
    }

    @Test
    fun loading_isQuiet_noSpinner() {
        // Spec 10: quiet loading, not a spinner in the middle of the screen.
        show(DashboardUiState(isLoading = true, circle = null))
        rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertCountEquals(0)
    }
}
