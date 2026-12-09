package com.fundcircle.app.domain.repository

import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.Expense
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.MonthlyFinancialReport
import com.fundcircle.app.domain.model.ReportType
import java.util.TimeZone

/**
 * Builds the text of a report export (ADR 0001, docs/adr/0001-on-device-csv-export.md).
 * Implemented in data/reports by LedgerCsvGenerator (RFC 4180 CSV); domain code depends only on
 * this interface.
 */
interface ReportGenerator {
    fun generateCsv(
        reportType: ReportType,
        circle: FundCircle,
        monthlyReport: MonthlyFinancialReport? = null,
        members: List<CircleMember> = emptyList(),
        deposits: List<Deposit> = emptyList(),
        expenses: List<Expense> = emptyList(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String
}
