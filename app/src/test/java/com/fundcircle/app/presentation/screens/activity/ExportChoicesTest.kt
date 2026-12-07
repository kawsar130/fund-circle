package com.fundcircle.app.presentation.screens.activity

import com.fundcircle.app.R
import com.fundcircle.app.domain.model.ReportPeriod
import com.fundcircle.app.domain.model.ReportType
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.YearMonth
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class ExportChoicesTest {

    private val dhaka = TimeZone.getTimeZone("Asia/Dhaka")
    private fun at(month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long =
        Calendar.getInstance(dhaka).apply { clear(); set(2026, month - 1, day, hour, minute) }.timeInMillis

    @Test
    fun types_inSheetOrder() {
        assertThat(ExportChoices.types).containsExactly(
            ReportType.MONTHLY_SUMMARY, ReportType.MEMBER_STATEMENT, ReportType.DEPOSIT_HISTORY, ReportType.EXPENSE_HISTORY
        ).inOrder()
        assertThat(ExportChoices.types.map { ExportChoices.label(it) }).containsExactly(
            R.string.export_type_monthly_summary, R.string.export_type_member_totals,
            R.string.export_type_deposits, R.string.export_type_expenses
        ).inOrder()
    }

    @Test
    fun thisMonth_isTheCurrentMonthInTheZone() {
        val now = at(12, 1, hour = 0, minute = 30) // still 30 Nov in UTC
        assertThat(ExportChoices.toReportPeriod(ExportPeriod.ThisMonth, now, dhaka)).isEqualTo(ReportPeriod.MonthYear(12, 2026))
    }

    @Test
    fun pickedMonth_passesThrough() {
        assertThat(ExportChoices.toReportPeriod(ExportPeriod.PickedMonth(YearMonth.of(2026, 3)), at(11, 30), dhaka))
            .isEqualTo(ReportPeriod.MonthYear(3, 2026))
    }

    @Test
    fun allTime_isAllTime() {
        assertThat(ExportChoices.toReportPeriod(ExportPeriod.AllTime, at(11, 30), dhaka)).isEqualTo(ReportPeriod.AllTime)
    }

    @Test
    fun pickableMonths_spanEarliestToNow_newestFirst() {
        assertThat(ExportChoices.pickableMonths(at(9, 14), at(11, 30), dhaka)).containsExactly(
            YearMonth.of(2026, 11), YearMonth.of(2026, 10), YearMonth.of(2026, 9)
        ).inOrder()
    }

    @Test
    fun pickableMonths_withoutEntries_isThisMonth() {
        assertThat(ExportChoices.pickableMonths(null, at(11, 30), dhaka)).containsExactly(YearMonth.of(2026, 11))
    }

    @Test
    fun pickableMonths_entryDatedInTheFuture_isThisMonthOnly() {
        assertThat(ExportChoices.pickableMonths(at(12, 5), at(11, 30), dhaka)).containsExactly(YearMonth.of(2026, 11))
    }

    @Test
    fun period_showsOnlyForMonthlySummary() {
        assertThat(ExportSheetState().showsPeriod).isTrue()
        assertThat(ExportSheetState(type = ReportType.DEPOSIT_HISTORY).showsPeriod).isFalse()
    }

    @Test
    fun monthLabel_readsMonthAndYear() {
        assertThat(ExportChoices.monthLabel(YearMonth.of(2026, 11), Locale.UK)).isEqualTo("November 2026")
    }
}
