package com.fundcircle.app.presentation.screens.entry

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.fundcircle.app.R
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.model.Reversal
import com.fundcircle.app.presentation.components.CHEVRON_TEST_TAG
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.fundcircle.app.testutil.aDeposit
import com.fundcircle.app.testutil.anExpense
import com.google.common.truth.Truth.assertThat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Entry as it renders for a given state (spec 6.5). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class EntryScreenTest {

    @get:Rule
    val rule = createComposeRule()

    private fun text(id: Int): String = ApplicationProvider.getApplicationContext<Context>().getString(id)

    private val zone = TimeZone.getDefault()
    private fun at(month: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance(zone).apply { clear(); set(2026, month - 1, day, hour, 0) }.timeInMillis

    private val now = at(11, 30)

    private val deposit = aDeposit(
        id = "dep-7f3a", fundId = "f1", memberDocId = "m1", memberEmail = "na@x.com", memberName = "Nasrin Akter",
        amount = 10_000L, depositDate = at(11, 24), paymentMethod = PaymentMethod.BANK_TRANSFER, note = "First part",
        createdAt = at(11, 24, hour = 15)
    )
    private val expense = anExpense(
        id = "exp-1", fundId = "f1", amount = 2_000L, expenseDate = at(11, 20), category = ExpenseCategory.OTHERS,
        description = "Registration fee", paymentMethod = PaymentMethod.CASH, paidBy = "", createdBy = "a", creatorEmail = "admin@x.com",
        isReversed = true, reversal = Reversal("Entered twice", at(11, 21), "admin@x.com")
    )

    private fun depositState(isAdmin: Boolean = true, isLocked: Boolean = false, d: Deposit = deposit) = EntryUiState(
        isLoading = false, txId = d.id, deposit = d, currency = Currency.BDT, isAdmin = isAdmin, isCircleLocked = isLocked, now = now,
        facts = EntryFacts.build(d, emptyList(), Currency.BDT, now, zone, Locale.getDefault())
    )

    private fun expenseState() = EntryUiState(
        isLoading = false, txId = expense.id, isExpense = true, expense = expense, currency = Currency.BDT, isAdmin = true, now = now,
        facts = EntryFacts.build(expense, emptyList(), Currency.BDT, now, zone, Locale.getDefault())
    )

    private val actions = mutableListOf<EntryUiAction>()

    private fun show(state: EntryUiState) {
        rule.setContent { FundCircleTheme(darkTheme = false) { EntryScreen(state = state, onAction = { actions += it }) } }
    }

    @Test
    fun deposit_showsSummaryAndFacts_withoutChevrons() {
        show(depositState())
        rule.onNodeWithText("+৳", substring = true, useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Deposit from Nasrin Akter").assertExists()
        listOf("From", "Date", "Method", "Note", "Recorded on", "Entry ID").forEach {
            rule.onNodeWithText(it, useUnmergedTree = true).performScrollTo().assertExists()
        }
        rule.onNodeWithText("Bank transfer", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("dep-7f3a", useUnmergedTree = true).assertExists()
        rule.onAllNodesWithTag(CHEVRON_TEST_TAG, useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun reversed_showsReversedPanel_andNoReverseAction() {
        show(expenseState())
        rule.onNodeWithText("Reversed", useUnmergedTree = true).performScrollTo().assertExists()
        rule.onNodeWithText("Entered twice", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("Reversed by", useUnmergedTree = true).assertExists()
        rule.onAllNodesWithText("Reverse entry").assertCountEquals(0)
    }

    @Test
    fun admin_seesReverseEntry_andOpensTheSheet() {
        show(depositState())
        rule.onNodeWithText("Reverse entry").performScrollTo().performClick()
        assertThat(actions).contains(EntryUiAction.OpenReverseSheet)
    }

    @Test
    fun member_hasNoReverseEntry() {
        show(depositState(isAdmin = false))
        rule.onAllNodesWithText("Reverse entry").assertCountEquals(0)
    }

    @Test
    fun lockedCircle_hasNoReverseEntry() {
        show(depositState(isLocked = true))
        rule.onAllNodesWithText("Reverse entry").assertCountEquals(0)
    }

    @Test
    fun pendingEntry_saysWaitingToSync() {
        show(depositState(d = deposit.copy(isPendingSync = true)))
        rule.onNodeWithText("Waiting to sync").assertExists()
    }

    @Test
    fun copyButton_hasAName_andIs48dp() {
        show(depositState())
        rule.onNodeWithContentDescription("Copy entry ID").performScrollTo()
            .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
    }

    @Test
    fun copyButton_putsTheEntryIdOnTheClipboard() {
        show(depositState())

        rule.onNodeWithContentDescription("Copy entry ID").performScrollTo().performClick()
        rule.waitForIdle()

        val clipboard = ApplicationProvider.getApplicationContext<Context>().getSystemService(ClipboardManager::class.java)
        assertThat(clipboard.primaryClip?.getItemAt(0)?.text?.toString()).isEqualTo(deposit.id)
    }

    @Test
    fun back_sendsClickBack() {
        show(depositState())
        rule.onNodeWithContentDescription("Back").performClick()
        assertThat(actions).contains(EntryUiAction.ClickBack)
    }

    @Test
    fun noOldChrome() {
        show(expenseState())
        listOf("Completed", "Posted", "Verified", "REVERSED", "Transparency", "Audit", "Transaction").forEach {
            rule.onAllNodesWithText(it, substring = true, ignoreCase = false).assertCountEquals(0)
        }
    }

    @Test
    fun aFailedLoad_saysSo_andOffersTryAgain() {
        show(EntryUiState(isLoading = false, loadProblem = EntryLoadProblem.FAILED))

        rule.onNodeWithText(text(R.string.entry_error_load_title)).assertExists()
        rule.onNodeWithText(text(R.string.common_try_again)).performClick()
        assertThat(actions).contains(EntryUiAction.Retry)
    }

    @Test
    fun aMissingEntry_isNotAvailable_withNoTryAgain() {
        show(EntryUiState(isLoading = false, loadProblem = EntryLoadProblem.NOT_FOUND))

        rule.onNodeWithText(text(R.string.entry_unavailable_title)).assertExists()
        rule.onNodeWithText(text(R.string.common_try_again)).assertDoesNotExist()
    }
}
