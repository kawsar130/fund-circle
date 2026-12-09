package com.fundcircle.app.presentation.screens.activity

import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.model.TransactionItem
import com.fundcircle.app.presentation.common.MoneyDirection
import com.fundcircle.app.presentation.common.MoneyText
import com.fundcircle.app.presentation.common.asUiText
import com.fundcircle.app.presentation.common.rowUiText
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/** The chips at the top of Activity (spec 6.4). */
enum class ActivityKind { ALL, MONEY_IN, MONEY_OUT }

/** What the Filters sheet holds. Method and date apply to deposits and expenses alike; category to expenses only. */
data class ActivityFilters(
    val method: PaymentMethod? = null,
    val category: ExpenseCategory? = null,
    val dateRange: ActivityDateRange? = null
) {
    val isAnyOn: Boolean get() = method != null || category != null || dateRange != null
}

/** One month of Activity: its entries, newest first, and totals over the entries that are not reversed. */
/**
 * What the screen shows for each payment method and category, so search matches the words people
 * see ("bank" finds "Bank transfer"). The screen sends them once; the view model has no Context.
 */
data class SearchLabels(
    /** Each method's words as Entry shows them and as a row's detail line says them. */
    val methods: Map<PaymentMethod, List<String>> = emptyMap(),
    val categories: Map<ExpenseCategory, String> = emptyMap(),
    /** The word a row shows instead of your own name ("You"), so searching it finds your deposits. */
    val you: String = ""
)

/** The words shown for every payment method and category, as [text] renders them. */
fun searchLabels(text: (UiText) -> String): SearchLabels = SearchLabels(
    methods = PaymentMethod.entries.associateWith { listOf(text(it.asUiText()), text(it.rowUiText())).distinct() },
    categories = ExpenseCategory.entries.associateWith { text(it.asUiText()) },
    you = text(UiText.StringResource(R.string.entry_row_you))
)

data class ActivityMonth(
    val year: Int,
    val month: Int,
    val moneyIn: Long,
    val moneyOut: Long,
    val entries: List<TransactionItem>
)

/**
 * Shapes Activity's list from the entries already loaded. The month totals are sums over this
 * list for display only (Invariant 2 as clarified); they are never shown as the circle's balance.
 */
object ActivityList {

    private val newestFirst = compareByDescending<TransactionItem> { it.timestamp }
        .thenByDescending { it.createdAt }
        .thenByDescending { it.id }

    fun build(
        deposits: List<TransactionItem>,
        expenses: List<TransactionItem>,
        kind: ActivityKind,
        filters: ActivityFilters,
        query: String,
        zone: TimeZone,
        labels: SearchLabels = SearchLabels(),
        selfEmail: String? = null
    ): List<ActivityMonth> {
        val includeDeposits = kind != ActivityKind.MONEY_OUT && filters.category == null
        val includeExpenses = kind != ActivityKind.MONEY_IN
        val needle = query.trim()

        val entries = buildList {
            if (includeDeposits) addAll(deposits)
            if (includeExpenses) addAll(expenses.filter { filters.category == null || it.category == filters.category })
        }.filter { entry ->
            (filters.method == null || entry.paymentMethod == filters.method) &&
                (filters.dateRange == null || filters.dateRange.contains(entry.timestamp, zone)) &&
                (needle.isEmpty() || entry.matches(needle, labels, selfEmail))
        }.sortedWith(newestFirst)

        val calendar = Calendar.getInstance(zone)
        return entries
            .groupBy { entry ->
                calendar.timeInMillis = entry.timestamp
                calendar.get(Calendar.YEAR) to calendar.get(Calendar.MONTH) + 1
            }
            .map { (yearMonth, monthEntries) ->
                val counted = monthEntries.filterNot { it.isReversed }
                ActivityMonth(
                    year = yearMonth.first,
                    month = yearMonth.second,
                    moneyIn = counted.filterNot { it.isExpense }.sumOf { it.amount },
                    moneyOut = counted.filter { it.isExpense }.sumOf { it.amount },
                    entries = monthEntries
                )
            }
    }

    /**
     * Matches what the row and Entry show: the title, the payer or member, the note, the method and
     * category labels, and "You" on your own deposits. A category without a label (before the screen sends them) matches its stored name.
     */
    private fun TransactionItem.matches(needle: String, labels: SearchLabels, selfEmail: String?): Boolean {
        fun String?.has() = this?.contains(needle, ignoreCase = true) == true
        val method = labels.methods[paymentMethod].orEmpty().any { it.has() }
        return if (isExpense) {
            // The stored name only stands in until the screen sends the label people see.
            val shownCategory = category?.let { labels.categories[it] ?: it.wireValue }
            title.has() || paidBy.has() || method || shownCategory.has()
        } else {
            // Same rule as the row's "You" (EntryRowContent): your own deposit, matched by email.
            val isSelf = selfEmail != null && memberEmail?.equals(selfEmail, ignoreCase = true) == true
            title.has() || memberEmail.has() || note.has() || method || (isSelf && labels.you.has())
        }
    }

    /** "+৳30,000 −৳8,500"; one side when the other is 0; "" when both are 0. */
    fun monthTotals(month: ActivityMonth, currency: Currency): String = listOfNotNull(
        month.moneyIn.takeIf { it > 0 }?.let { MoneyText.signed(it, currency, MoneyDirection.In) },
        month.moneyOut.takeIf { it > 0 }?.let { MoneyText.signed(it, currency, MoneyDirection.Out) }
    ).joinToString(" ")

    /** "November 2026". */
    fun monthLabel(month: ActivityMonth, locale: Locale): String {
        val calendar = Calendar.getInstance().apply { clear(); set(month.year, month.month - 1, 1) }
        return SimpleDateFormat("LLLL yyyy", locale).format(calendar.time)
    }
}
