package com.fundcircle.app.presentation.screens.activity

import androidx.annotation.StringRes
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.ReportPeriod
import com.fundcircle.app.domain.model.ReportType
import java.time.Instant
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.TimeZone

/** The period of a Monthly summary export (spec 6.4). */
sealed interface ExportPeriod {
    data object ThisMonth : ExportPeriod
    data class PickedMonth(val month: YearMonth) : ExportPeriod
    data object AllTime : ExportPeriod
}

/** What the Export sheet holds while it is open. */
data class ExportSheetState(
    val type: ReportType = ReportType.MONTHLY_SUMMARY,
    val period: ExportPeriod = ExportPeriod.ThisMonth,
    val isPickingMonth: Boolean = false,
    val isExporting: Boolean = false,
    /** Why the last export failed, shown inside the sheet. */
    val error: UiText? = null
) {
    /** Only Monthly summary uses a period; the other reports export everything. */
    val showsPeriod: Boolean get() = type == ReportType.MONTHLY_SUMMARY
}

object ExportChoices {

    val types: List<ReportType> = listOf(
        ReportType.MONTHLY_SUMMARY,
        ReportType.MEMBER_STATEMENT,
        ReportType.DEPOSIT_HISTORY,
        ReportType.EXPENSE_HISTORY
    )

    @StringRes
    fun label(type: ReportType): Int = when (type) {
        ReportType.MONTHLY_SUMMARY -> R.string.export_type_monthly_summary
        ReportType.MEMBER_STATEMENT -> R.string.export_type_member_totals
        ReportType.DEPOSIT_HISTORY -> R.string.export_type_deposits
        ReportType.EXPENSE_HISTORY -> R.string.export_type_expenses
    }

    fun toReportPeriod(period: ExportPeriod, now: Long, zone: TimeZone): ReportPeriod = when (period) {
        ExportPeriod.ThisMonth -> monthOf(now, zone).let { ReportPeriod.MonthYear(it.monthValue, it.year) }
        is ExportPeriod.PickedMonth -> ReportPeriod.MonthYear(period.month.monthValue, period.month.year)
        ExportPeriod.AllTime -> ReportPeriod.AllTime
    }

    /** From the month of the earliest entry to this month, newest first; this month alone when there are no entries. */
    fun pickableMonths(earliestEntry: Long?, now: Long, zone: TimeZone): List<YearMonth> {
        val current = monthOf(now, zone)
        val first = earliestEntry?.let { monthOf(it, zone) }?.takeIf { it.isBefore(current) } ?: current
        return generateSequence(current) { it.minusMonths(1) }.takeWhile { !it.isBefore(first) }.toList()
    }

    /** "November 2026". */
    fun monthLabel(month: YearMonth, locale: Locale): String =
        DateTimeFormatter.ofPattern("LLLL yyyy", locale).format(month)

    private fun monthOf(epochMs: Long, zone: TimeZone): YearMonth =
        YearMonth.from(Instant.ofEpochMilli(epochMs).atZone(zone.toZoneId()))
}
