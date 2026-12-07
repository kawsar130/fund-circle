package com.fundcircle.app.presentation.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.Expense
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.model.VoidMetadata
import com.fundcircle.app.presentation.screens.detail.EntryFacts
import com.fundcircle.app.presentation.screens.detail.ReverseEntrySheet
import com.fundcircle.app.presentation.screens.detail.TransactionDetailScreen
import com.fundcircle.app.presentation.screens.detail.TransactionDetailUiState
import com.fundcircle.app.presentation.screens.ledger.ActivityFilters
import com.fundcircle.app.presentation.screens.ledger.ActivityMonth
import com.fundcircle.app.presentation.screens.ledger.ExportPeriod
import com.fundcircle.app.presentation.screens.ledger.ExportSheet
import com.fundcircle.app.presentation.screens.ledger.ExportSheetState
import com.fundcircle.app.presentation.screens.ledger.FiltersSheet
import com.fundcircle.app.presentation.screens.ledger.LedgerUiState
import com.fundcircle.app.presentation.screens.ledger.TransactionsLedgerScreen
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.fundcircle.app.testutil.SCREENSHOTS
import com.fundcircle.app.testutil.SCREENSHOT_OPTIONS
import com.fundcircle.app.testutil.aDeposit
import com.fundcircle.app.testutil.aTransactionItem
import com.fundcircle.app.testutil.anExpense
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.time.YearMonth
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Activity, its sheets, Entry and Reverse entry, in light and dark. Record with
 * `./gradlew :app:recordRoborazziDebug --tests '*ActivityScreenshotTest'` and compare with
 * docs/design/mockups/direction-c.html.
 */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ActivityScreenshotTest {

    @get:Rule
    val rule = createComposeRule()

    private val zone = TimeZone.getDefault()
    private fun at(month: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance(zone).apply { clear(); set(2026, month - 1, day, hour, 0) }.timeInMillis

    private val now = at(11, 30, 10)

    private fun deposit(id: String, name: String, email: String, amount: Long, month: Int, day: Int, method: PaymentMethod) =
        aTransactionItem(id = id, fundId = "f1", isExpense = false, title = name, amount = amount, timestamp = at(month, day),
            paymentMethod = method, isVoid = false, memberEmail = email)

    private fun expense(id: String, what: String, amount: Long, month: Int, day: Int, paidBy: String? = null, reason: String? = null) =
        aTransactionItem(id = id, fundId = "f1", isExpense = true, title = what, amount = amount, timestamp = at(month, day),
            paymentMethod = PaymentMethod.CASH, isVoid = reason != null, voidReason = reason, paidBy = paidBy,
            category = ExpenseCategory.LEGAL_AND_DOCUMENTATION)

    private val activity = LedgerUiState(
        isLoading = false,
        months = listOf(
            ActivityMonth(2026, 11, moneyIn = 30_000L, moneyOut = 8_500L, entries = listOf(
                deposit("d1", "Kawsar Ahmed", "ka@x.com", 5_000L, 11, 29, PaymentMethod.CASH),
                expense("e1", "Land survey fee", 8_500L, 11, 28, paidBy = "Rahim"),
                deposit("d2", "Nasrin Akter", "na@x.com", 10_000L, 11, 24, PaymentMethod.BANK_TRANSFER),
                expense("e2", "Registration fee", 2_000L, 11, 22, reason = "entered twice"),
                deposit("d3", "Tanvir Hasan", "th@x.com", 5_000L, 11, 21, PaymentMethod.MOBILE_BANKING),
                deposit("d4", "Farhana Islam", "fi@x.com", 10_000L, 11, 20, PaymentMethod.CASH)
            )),
            ActivityMonth(2026, 10, moneyIn = 25_000L, moneyOut = 0L, entries = listOf(
                deposit("d5", "Rahim Uddin", "ru@x.com", 25_000L, 10, 30, PaymentMethod.BANK_TRANSFER)
            ))
        ),
        hasAnyEntries = true, currency = Currency.BDT, selfEmail = "ka@x.com", now = now, isAdmin = true
    )

    private val depositEntry = aDeposit(
        id = "dep-7f3a91", fundId = "f1", memberDocId = "m1", memberEmail = "na@x.com", memberName = "Nasrin Akter",
        amount = 10_000L, depositDate = at(11, 24), paymentMethod = PaymentMethod.BANK_TRANSFER, note = "First part of the land payment",
        createdAt = at(11, 24, 15)
    )
    private val reversedExpense = anExpense(
        id = "exp-22c0", fundId = "f1", amount = 2_000L, expenseDate = at(11, 22), category = ExpenseCategory.LEGAL_AND_DOCUMENTATION,
        description = "Registration fee", paymentMethod = PaymentMethod.CASH, paidBy = "Rahim", createdBy = "a",
        creatorEmail = "ka@x.com", createdAt = at(11, 22, 9),
        isVoid = true, voidMetadata = VoidMetadata("Entered twice", at(11, 23, 18), "ka@x.com")
    )

    private fun entryState(deposit: Deposit? = null, expense: Expense? = null) = TransactionDetailUiState(
        isLoading = false, isExpense = expense != null, deposit = deposit, expense = expense, currency = Currency.BDT,
        isAdmin = true, now = now,
        facts = deposit?.let { EntryFacts.build(it, emptyList(), Currency.BDT, now, zone, Locale.UK) }
            ?: EntryFacts.build(expense!!, emptyList(), Currency.BDT, now, zone, Locale.UK)
    )

    private fun capture(name: String, dark: Boolean, content: @Composable () -> Unit) {
        rule.setContent { FundCircleTheme(darkTheme = dark) { content() } }
        rule.onRoot().captureRoboImage("$SCREENSHOTS/$name.png", roborazziOptions = SCREENSHOT_OPTIONS)
    }

    /** Sheets open in their own window, so capture the whole screen. */
    private fun captureSheet(name: String, dark: Boolean, content: @Composable () -> Unit) {
        rule.setContent { FundCircleTheme(darkTheme = dark) { content() } }
        rule.waitForIdle()
        captureScreenRoboImage("$SCREENSHOTS/$name.png", roborazziOptions = SCREENSHOT_OPTIONS)
    }

    @Test fun activity_light() = capture("activity_light", false) { TransactionsLedgerScreen(state = activity, onAction = {}) }
    @Test fun activity_dark() = capture("activity_dark", true) { TransactionsLedgerScreen(state = activity, onAction = {}) }
    @Test fun activity_search_light() = capture("activity_search_light", false) {
        TransactionsLedgerScreen(state = activity.copy(isSearchActive = true, searchQuery = "nasrin"), onAction = {})
    }
    @Test fun filters_light() = captureSheet("filters_light", false) {
        FiltersSheet(filters = ActivityFilters(category = ExpenseCategory.LEGAL_AND_DOCUMENTATION), onAction = {})
    }
    @Test fun export_light() = captureSheet("export_light", false) {
        ExportSheet(state = ExportSheetState(period = ExportPeriod.PickedMonth(YearMonth.of(2026, 10))), pickableMonths = emptyList(), onAction = {})
    }
    @Test fun export_dark() = captureSheet("export_dark", true) {
        ExportSheet(state = ExportSheetState(), pickableMonths = emptyList(), onAction = {})
    }
    @Test fun entry_deposit_light() = capture("entry_deposit_light", false) {
        TransactionDetailScreen(state = entryState(deposit = depositEntry), onAction = {})
    }
    @Test fun entry_deposit_dark() = capture("entry_deposit_dark", true) {
        TransactionDetailScreen(state = entryState(deposit = depositEntry), onAction = {})
    }
    @Test fun entry_reversed_light() = capture("entry_reversed_light", false) {
        TransactionDetailScreen(state = entryState(expense = reversedExpense), onAction = {})
    }
    @Test fun reverse_sheet_light() = captureSheet("reverse_sheet_light", false) {
        ReverseEntrySheet(isReversing = false, error = null, onConfirm = {}, onDismiss = {})
    }
    @Test fun reverse_sheet_dark() = captureSheet("reverse_sheet_dark", true) {
        ReverseEntrySheet(isReversing = false, error = null, onConfirm = {}, onDismiss = {})
    }
}
