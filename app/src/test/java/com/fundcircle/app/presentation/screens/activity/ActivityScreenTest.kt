package com.fundcircle.app.presentation.screens.activity

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToKeyAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performScrollToNode
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.presentation.theme.FundCircleTheme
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

/** Activity as it renders for a given state (spec 6.4). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ActivityScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private val zone = TimeZone.getDefault()
    private fun at(month: Int, day: Int): Long =
        Calendar.getInstance(zone).apply { clear(); set(2026, month - 1, day, 12, 0) }.timeInMillis

    private val now = at(11, 30)

    private val mine = aTransactionItem(
        id = "d1", fundId = "f1", isExpense = false, title = "Kawsar Ahmed", amount = 20_000L, timestamp = at(11, 29),
        paymentMethod = PaymentMethod.CASH, isReversed = false, memberEmail = "ka@x.com"
    )
    private val nasrin = mine.copy(id = "d2", title = "Nasrin Akter", amount = 10_000L, timestamp = at(11, 24), memberEmail = "na@x.com",
        paymentMethod = PaymentMethod.BANK_TRANSFER)
    private val survey = aTransactionItem(
        id = "e1", fundId = "f1", isExpense = true, title = "Land survey fee", amount = 8_500L, timestamp = at(11, 28),
        paymentMethod = PaymentMethod.CASH, isReversed = false, category = ExpenseCategory.OTHERS, paidBy = "Rahim"
    )
    private val registration = survey.copy(id = "e2", title = "Registration fee", amount = 2_000L, timestamp = at(11, 20),
        isReversed = true, reversalReason = "entered twice")

    private val november = ActivityMonth(2026, 11, moneyIn = 30_000L, moneyOut = 8_500L,
        entries = listOf(mine, survey, nasrin, registration))

    private fun state(
        months: List<ActivityMonth> = listOf(november),
        hasAnyEntries: Boolean = true,
        isAdmin: Boolean = true,
        isLocked: Boolean = false,
        filters: ActivityFilters = ActivityFilters(),
        isSearchActive: Boolean = false,
        searchQuery: String = ""
    ) = ActivityUiState(
        isLoading = false, months = months, hasAnyEntries = hasAnyEntries, currency = Currency.BDT,
        selfEmail = "ka@x.com", now = now, isAdmin = isAdmin, isLocked = isLocked, filters = filters,
        isSearchActive = isSearchActive, searchQuery = searchQuery
    )

    private val actions = mutableListOf<ActivityUiAction>()

    private fun show(state: ActivityUiState) {
        rule.setContent { FundCircleTheme(darkTheme = false) { ActivityScreen(state = state, onAction = { actions += it }) } }
    }

    @Test
    fun showsMonthsWithTotals() {
        show(state())
        rule.onNodeWithText("Activity").assertExists()
        rule.onNodeWithText("November 2026").assertExists()
        rule.onNodeWithText("+৳30,000 −৳8,500").assertExists()
        rule.onNodeWithText("You", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Yesterday, cash", useUnmergedTree = true).assertExists()
    }

    @Test
    fun eachEntry_isItsOwnListItem_soItAnimatesOnItsOwn() {
        show(state())

        // A key exists for every entry only when each entry is its own lazy item (Modifier.animateItem per row).
        rule.onNode(hasScrollToKeyAction()).performScrollToKey("month-2026-11-e2")
        rule.onNodeWithText("Registration fee", substring = true, useUnmergedTree = true).assertExists()
    }

    @Test
    fun reversedEntry_readsReversed() {
        show(state())
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Registration fee", substring = true))
        rule.onNodeWithText("Reversed: entered twice", useUnmergedTree = true).assertExists()
    }

    @Test
    fun chips_sendSelectKind() {
        show(state())
        rule.onNodeWithText("Money in").performClick()
        rule.onNodeWithText("Money out").performClick()
        rule.onNodeWithText("All").performClick()
        rule.onNodeWithText("Filters").performClick()
        assertThat(actions).containsExactly(
            ActivityUiAction.SelectKind(ActivityKind.MONEY_IN),
            ActivityUiAction.SelectKind(ActivityKind.MONEY_OUT),
            ActivityUiAction.SelectKind(ActivityKind.ALL),
            ActivityUiAction.OpenFilters
        ).inOrder()
    }

    @Test
    fun filtersChip_looksSelected_whenAFilterIsOn() {
        show(state(filters = ActivityFilters(method = PaymentMethod.CASH)))
        rule.onNodeWithText("Filters").assertIsSelected()
    }

    @Test
    fun filtersChip_notSelected_withoutFilters() {
        show(state())
        rule.onNodeWithText("Filters").assertIsNotSelected()
    }

    @Test
    fun noMatches_showsNoResults_notEmptyCircle() {
        show(state(months = emptyList(), hasAnyEntries = true, searchQuery = "zzz", isSearchActive = true))
        rule.onNodeWithText("No matching entries").assertExists()
        rule.onAllNodesWithText("No entries yet").assertCountEquals(0)
        rule.onNodeWithText("Clear filters").performClick()
        assertThat(actions).contains(ActivityUiAction.ClearFilters)
    }

    @Test
    fun emptyCircle_forAdmin_offersTheFirstEntry() {
        show(state(months = emptyList(), hasAnyEntries = false))
        rule.onNodeWithText("No entries yet").assertExists()
        rule.onAllNodesWithText("Add entry").assertCountEquals(0)
        rule.onNodeWithText("Add the first entry").performClick()
        assertThat(actions).contains(ActivityUiAction.AddEntry)
    }

    @Test
    fun addEntry_showsForAdmin() {
        show(state())
        rule.onNodeWithText("Add entry").performClick()
        assertThat(actions).contains(ActivityUiAction.AddEntry)
    }

    @Test
    fun addEntry_hiddenForMembers() {
        show(state(isAdmin = false))
        rule.onAllNodesWithText("Add entry").assertCountEquals(0)
    }

    @Test
    fun addEntry_hiddenWhenLocked_withStatusLine() {
        show(state(isLocked = true))
        rule.onAllNodesWithText("Add entry").assertCountEquals(0)
        rule.onNodeWithText("This circle is locked. No new entries.").assertExists()
    }

    @Test
    fun search_opensFromTheTopBar() {
        show(state())
        rule.onNodeWithContentDescription("Search").performClick()
        rule.onNodeWithContentDescription("Export").performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        assertThat(actions).containsExactly(ActivityUiAction.ToggleSearch, ActivityUiAction.OpenExport, ActivityUiAction.NavigateBack).inOrder()
    }

    @Test
    fun searchField_showsWhileSearching_andCancelCloses() {
        show(state(isSearchActive = true))
        rule.onAllNodesWithContentDescription("Export").assertCountEquals(0)
        rule.onNodeWithText("Cancel").performClick()
        assertThat(actions).containsExactly(ActivityUiAction.ToggleSearch)
    }

    @Test
    fun tappingARow_opensTheEntry() {
        show(state())
        rule.onNodeWithText("Nasrin Akter", substring = true).performClick()
        assertThat(actions).contains(ActivityUiAction.OpenEntry(txId = "d2", isExpense = false))
    }

    @Test
    fun topBar_staysOnScreen_whenTheListScrolls() {
        val many = (1..20).map { nasrin.copy(id = "d$it", title = "Member $it") }
        show(state(months = listOf(november.copy(entries = many))))
        rule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Member 20", substring = true))
        rule.onAllNodesWithText("November 2026").assertCountEquals(0)
        rule.onNodeWithContentDescription("Back").assertIsDisplayed()
        rule.onNodeWithContentDescription("Search").assertIsDisplayed()
    }

    @Test
    fun offline_showsStatusLine() {
        show(state().copy(isOffline = true))
        rule.onNodeWithText("Offline. Showing saved data.").assertExists()
    }

    @Test
    fun noOldChrome() {
        show(state())
        listOf("Transactions Ledger", "Ledger", "Export Ledger", "Capital", "Operational", "REVERSED").forEach {
            rule.onAllNodesWithText(it, substring = true, ignoreCase = false).assertCountEquals(0)
        }
    }

    @Test
    fun loadError_showsTheError_notAnEmptyCircle() {
        show(state(months = emptyList(), hasAnyEntries = false).copy(loadError = com.fundcircle.app.core.common.UiText.DynamicString("Could not reach the server")))
        rule.onNodeWithText("Could not load activity").assertExists()
        rule.onNodeWithText("Could not reach the server").assertExists()
        rule.onAllNodesWithText("No entries yet").assertCountEquals(0)
        rule.onNodeWithText("Try again").performClick()
        assertThat(actions).contains(ActivityUiAction.Retry)
    }

    @Test
    fun chipOnlyEmpty_saysNoMoneyIn_withoutClearFilters() {
        show(state(months = emptyList(), hasAnyEntries = true).copy(kind = ActivityKind.MONEY_IN))
        rule.onNodeWithText("No money in yet").assertExists()
        rule.onAllNodesWithText("Clear filters").assertCountEquals(0)
    }

    @Test
    fun chipOnlyEmpty_saysNoMoneyOut() {
        show(state(months = emptyList(), hasAnyEntries = true).copy(kind = ActivityKind.MONEY_OUT))
        rule.onNodeWithText("No money out yet").assertExists()
    }
}
