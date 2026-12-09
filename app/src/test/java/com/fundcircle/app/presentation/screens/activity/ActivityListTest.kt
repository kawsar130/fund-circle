package com.fundcircle.app.presentation.screens.activity

import com.fundcircle.app.core.common.DateUtils
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.model.TransactionItem
import com.fundcircle.app.testutil.aTransactionItem
import com.google.common.truth.Truth.assertThat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Test

class ActivityListTest {

    private val dhaka = TimeZone.getTimeZone("Asia/Dhaka")

    private fun at(month: Int, day: Int, hour: Int = 12, minute: Int = 0, zone: TimeZone = dhaka): Long =
        Calendar.getInstance(zone).apply { clear(); set(2026, month - 1, day, hour, minute) }.timeInMillis

    private fun deposit(id: String, amount: Long, time: Long, name: String = "Nasrin Akter", email: String = "na@x.com",
                        note: String? = null, method: PaymentMethod = PaymentMethod.CASH, isReversed: Boolean = false) =
        aTransactionItem(id = id, fundId = "f1", isExpense = false, title = name, amount = amount, timestamp = time,
            paymentMethod = method, isReversed = isReversed, memberEmail = email, note = note)

    private fun expense(id: String, amount: Long, time: Long, title: String = "Land survey fee", paidBy: String? = null,
                        category: ExpenseCategory = ExpenseCategory.LEGAL_AND_DOCUMENTATION,
                        method: PaymentMethod = PaymentMethod.CASH, isReversed: Boolean = false) =
        aTransactionItem(id = id, fundId = "f1", isExpense = true, title = title, amount = amount, timestamp = time,
            paymentMethod = method, isReversed = isReversed, category = category, paidBy = paidBy)

    private fun build(
        deposits: List<TransactionItem>,
        expenses: List<TransactionItem>,
        kind: ActivityKind = ActivityKind.ALL,
        filters: ActivityFilters = ActivityFilters(),
        query: String = "",
        labels: SearchLabels = SearchLabels(),
        selfEmail: String? = null
    ) = ActivityList.build(deposits, expenses, kind, filters, query, dhaka, labels, selfEmail)

    private fun ids(months: List<ActivityMonth>) = months.flatMap { m -> m.entries.map { it.id } }

    @Test
    fun build_mergesDepositsAndExpenses_newestFirst() {
        val months = build(
            deposits = listOf(deposit("d1", 5_000, at(11, 29)), deposit("d2", 10_000, at(11, 24))),
            expenses = listOf(expense("e1", 8_500, at(11, 28)))
        )
        assertThat(ids(months)).containsExactly("d1", "e1", "d2").inOrder()
    }

    @Test
    fun build_sameTime_isOrderedByCreatedAtThenId() {
        val t = at(11, 20)
        val months = build(
            deposits = listOf(deposit("a", 1, t).copy(createdAt = 5), deposit("b", 1, t).copy(createdAt = 9)),
            expenses = listOf(expense("c", 1, t).copy(createdAt = 5))
        )
        assertThat(ids(months)).containsExactly("b", "c", "a").inOrder()
    }

    @Test
    fun build_groupsByMonth_newestMonthFirst() {
        val months = build(
            deposits = listOf(deposit("d1", 5_000, at(11, 2)), deposit("d2", 1_000, at(10, 30)), deposit("d3", 1_000, at(9, 1))),
            expenses = emptyList()
        )
        assertThat(months.map { it.year to it.month }).containsExactly(2026 to 11, 2026 to 10, 2026 to 9).inOrder()
    }

    @Test
    fun build_groupsByMonthInTheGivenZone() {
        val lateNovember = at(11, 30, hour = 23, minute = 30)   // 17:30 UTC
        val earlyDecember = at(12, 1, hour = 0, minute = 30)    // 18:30 UTC on 30 Nov
        val months = build(listOf(deposit("nov", 1, lateNovember), deposit("dec", 1, earlyDecember)), emptyList())
        assertThat(months.map { it.month to it.entries.map { e -> e.id } })
            .containsExactly(12 to listOf("dec"), 11 to listOf("nov")).inOrder()
    }

    @Test
    fun build_moneyIn_keepsDepositsOnly() {
        val months = build(listOf(deposit("d1", 1, at(11, 2))), listOf(expense("e1", 1, at(11, 3))), kind = ActivityKind.MONEY_IN)
        assertThat(ids(months)).containsExactly("d1")
    }

    @Test
    fun build_moneyOut_keepsExpensesOnly() {
        val months = build(listOf(deposit("d1", 1, at(11, 2))), listOf(expense("e1", 1, at(11, 3))), kind = ActivityKind.MONEY_OUT)
        assertThat(ids(months)).containsExactly("e1")
    }

    @Test
    fun build_category_dropsDeposits() {
        val months = build(
            deposits = listOf(deposit("d1", 1, at(11, 2))),
            expenses = listOf(expense("e1", 1, at(11, 3)), expense("e2", 1, at(11, 4), category = ExpenseCategory.OTHERS)),
            filters = ActivityFilters(category = ExpenseCategory.OTHERS)
        )
        assertThat(ids(months)).containsExactly("e2")
    }

    @Test
    fun build_methodAndDate_applyToBoth() {
        val day = DateUtils.localEpochToDatePickerUtc(at(11, 3), dhaka)
        val months = build(
            deposits = listOf(
                deposit("d-bank", 1, at(11, 3), method = PaymentMethod.BANK_TRANSFER),
                deposit("d-cash", 1, at(11, 3)),
                deposit("d-other-day", 1, at(11, 4), method = PaymentMethod.BANK_TRANSFER)
            ),
            expenses = listOf(expense("e-bank", 1, at(11, 3, hour = 20), method = PaymentMethod.BANK_TRANSFER)),
            filters = ActivityFilters(method = PaymentMethod.BANK_TRANSFER, dateRange = ActivityDateRange(day, day))
        )
        assertThat(ids(months)).containsExactly("e-bank", "d-bank").inOrder()
    }

    @Test
    fun build_query_matchesTheSameFieldsAsToday() {
        val deposits = listOf(
            deposit("by-name", 1, at(11, 1), name = "Tanvir Hasan", email = "t@x.com"),
            deposit("by-email", 1, at(11, 2), name = "A", email = "tanvir.h@x.com"),
            deposit("by-note", 1, at(11, 3), name = "B", email = "b@x.com", note = "For TANVIR"),
            deposit("none", 1, at(11, 4), name = "C", email = "c@x.com")
        )
        val expenses = listOf(
            expense("by-title", 1, at(11, 5), title = "Tanvir's taxi"),
            expense("by-paid-by", 1, at(11, 6), title = "Fee", paidBy = "Tanvir"),
            expense("by-category", 1, at(11, 7), title = "Fee", category = ExpenseCategory.TRAVEL_AND_TRANSPORTATION),
            expense("no-match", 1, at(11, 8), title = "Fee")
        )
        assertThat(ids(build(deposits, expenses, query = "  tanvir "))).containsExactly("by-paid-by", "by-title", "by-note", "by-email", "by-name")
        assertThat(ids(build(deposits, expenses, query = "travel"))).containsExactly("by-category")
        assertThat(ids(build(deposits, expenses, query = " "))).hasSize(8)
    }

    @Test
    fun build_reversedEntries_areListedButNotCounted() {
        val months = build(
            deposits = listOf(deposit("d1", 10_000, at(11, 24))),
            expenses = listOf(expense("e1", 8_500, at(11, 28)), expense("e2", 2_000, at(11, 20), isReversed = true))
        )
        val november = months.single()
        assertThat(november.moneyIn).isEqualTo(10_000)
        assertThat(november.moneyOut).isEqualTo(8_500)
        assertThat(november.entries).hasSize(3)
    }

    @Test
    fun monthTotals_bothSides() {
        val month = ActivityMonth(2026, 11, moneyIn = 30_000, moneyOut = 8_500, entries = emptyList())
        assertThat(ActivityList.monthTotals(month, Currency.BDT)).isEqualTo("+৳30,000 −৳8,500")
    }

    @Test
    fun monthTotals_oneSide() {
        assertThat(ActivityList.monthTotals(ActivityMonth(2026, 11, 30_000, 0, emptyList()), Currency.BDT)).isEqualTo("+৳30,000")
        assertThat(ActivityList.monthTotals(ActivityMonth(2026, 11, 0, 8_500, emptyList()), Currency.BDT)).isEqualTo("−৳8,500")
    }

    @Test
    fun monthTotals_allReversed_isBlank() {
        assertThat(ActivityList.monthTotals(ActivityMonth(2026, 11, 0, 0, emptyList()), Currency.BDT)).isEmpty()
    }

    @Test
    fun monthLabel_readsMonthAndYear() {
        assertThat(ActivityList.monthLabel(ActivityMonth(2026, 11, 0, 0, emptyList()), Locale.UK)).isEqualTo("November 2026")
    }

    @Test
    fun filters_isAnyOn() {
        assertThat(ActivityFilters().isAnyOn).isFalse()
        assertThat(ActivityFilters(method = PaymentMethod.CASH).isAnyOn).isTrue()
    }

    @Test
    fun search_findsAnEntryByItsShownPaymentMethod() {
        val months = build(
            deposits = listOf(deposit("d1", 500L, at(11, 2), method = PaymentMethod.BANK_TRANSFER), deposit("d2", 300L, at(11, 3))),
            expenses = emptyList(),
            query = "bank",
            labels = SearchLabels(methods = mapOf(PaymentMethod.BANK_TRANSFER to listOf("Bank transfer"), PaymentMethod.CASH to listOf("Cash")))
        )

        assertThat(ids(months)).containsExactly("d1")
    }

    @Test
    fun search_findsAnExpenseByItsShownCategory() {
        val months = build(
            deposits = emptyList(),
            expenses = listOf(expense("e1", 900L, at(11, 4))),
            query = "paperwork",
            labels = SearchLabels(categories = mapOf(ExpenseCategory.LEGAL_AND_DOCUMENTATION to "Legal paperwork"))
        )

        assertThat(ids(months)).containsExactly("e1")
    }

    @Test
    fun search_beforeTheScreenSendsLabels_stillMatchesTheStoredCategory() {
        val months = build(deposits = emptyList(), expenses = listOf(expense("e1", 900L, at(11, 4))), query = "legal")

        assertThat(ids(months)).containsExactly("e1")
    }

    @Test
    fun search_withALabel_doesNotMatchTheStoredName() {
        val months = build(
            deposits = emptyList(),
            expenses = listOf(expense("e1", 900L, at(11, 4))),
            query = "legal",
            labels = SearchLabels(categories = mapOf(ExpenseCategory.LEGAL_AND_DOCUMENTATION to "Paperwork"))
        )

        // The row shows "Paperwork"; the stored "Legal & Documentation" is never on screen.
        assertThat(ids(months)).isEmpty()
    }

    @Test
    fun search_findsAnEntryByItsRowWord() {
        // The row says "Today, by bank" in a translation where Entry says "Bank transfer".
        val months = build(
            deposits = listOf(deposit("d1", 5_000, at(11, 4), method = PaymentMethod.BANK_TRANSFER), deposit("d2", 5_000, at(11, 3))),
            expenses = emptyList(),
            query = "by bank",
            labels = SearchLabels(methods = mapOf(PaymentMethod.BANK_TRANSFER to listOf("Bank transfer", "by bank"), PaymentMethod.CASH to listOf("Cash", "cash")))
        )

        assertThat(ids(months)).containsExactly("d1")
    }

    @Test
    fun search_you_findsYourOwnDeposits() {
        // A row shows "You" for your own deposit, so searching that word finds it.
        val months = build(
            deposits = listOf(
                deposit("mine", 5_000, at(11, 4), email = "Kawsar@Example.com"),
                deposit("theirs", 5_000, at(11, 3), email = "nasrin@example.com")
            ),
            expenses = emptyList(),
            query = "you",
            labels = SearchLabels(you = "You"),
            selfEmail = "kawsar@example.com"
        )

        assertThat(ids(months)).containsExactly("mine")
    }

    @Test
    fun search_you_withoutASignedInEmail_findsNothing() {
        val months = build(
            deposits = listOf(deposit("mine", 5_000, at(11, 4), email = "kawsar@example.com")),
            expenses = emptyList(),
            query = "you",
            labels = SearchLabels(you = "You")
        )

        assertThat(ids(months)).isEmpty()
    }
}
