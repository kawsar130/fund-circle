package com.fundcircle.app.data.reports

import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.Expense
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.MonthlyFinancialReport
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.model.Reversal
import com.fundcircle.app.testutil.aCircle
import com.fundcircle.app.testutil.aDeposit
import com.fundcircle.app.testutil.aMember
import com.fundcircle.app.testutil.anExpense
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test

class LedgerCsvGeneratorTest {

    private lateinit var generator: LedgerCsvGenerator

    private val sampleCircle = aCircle(
        id = "circle-1",
        name = "Green Valley Property, LLC",
        currency = Currency.BDT,
        description = "Investment circle",
        adminId = "user-1",
        adminEmail = "admin@example.com",
        memberEmails = listOf("admin@example.com", "member@example.com"),
        memberCount = 2,
        totalDeposits = 1450000L,
        totalExpenses = 88000L,
        recordedBalance = 1362000L,
        isLocked = false,
        createdAt = 1700000000000L
    )

    @Before
    fun setUp() {
        generator = LedgerCsvGenerator()
    }

    @Test
    fun `generateMonthlySummaryCsv prepends UTF-8 BOM and outputs valid RFC 4180 format`() {
        val report = MonthlyFinancialReport(
            circleName = "Green Valley Property, LLC",
            currency = Currency.BDT,
            periodDisplay = "November 2026",
            openingBalance = 1362000L,
            totalDeposits = 100000L,
            totalExpenses = 12000L,
            netChange = 88000L,
            closingBalance = 1450000L,
            transactionCount = 5
        )

        val csv = generator.generateMonthlySummaryCsv(sampleCircle, report)

        assertThat(csv.startsWith(LedgerCsvGenerator.UTF8_BOM)).isTrue()
        assertThat(csv).contains("Month,Opening Balance,Total Deposits,Total Expenses,Net Change,Closing Balance")
        assertThat(csv).contains("November 2026,1362000,100000,12000,88000,1450000")
        // No float or poisha decimals
        assertThat(csv).doesNotContain(".00")
    }

    @Test
    fun `generateMemberStatementCsv escapes quotes and commas and counts deposits`() {
        val members = listOf(
            aMember(
                memberDocId = "u-1",
                memberCode = "FC-001",
                name = "Ahmed, Kawsar",
                email = "kawsar@example.com",
                role = MemberRole.ADMIN,
                status = MemberStatus.ACTIVE,
                totalContributed = 300000L,
                joinedAt = 1700000000000L,
                lastActiveAt = 1700000000000L
            ),
            aMember(
                memberDocId = "u-2",
                memberCode = "FC-002",
                name = "Tariqul \"Invest\" Islam",
                email = "tariqul@example.com",
                role = MemberRole.MEMBER,
                status = MemberStatus.ACTIVE,
                totalContributed = 200000L,
                joinedAt = 1700000000000L,
                lastActiveAt = 1700000000000L
            )
        )

        val deposits = listOf(
            aDeposit(
                id = "dep-1",
                fundId = "circle-1",
                memberDocId = "FC-001",
                memberEmail = "kawsar@example.com",
                memberName = "Ahmed, Kawsar",
                amount = 150000L,
                depositDate = 1700000000000L,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                note = "Tranche 1"
            ),
            aDeposit(
                id = "dep-2",
                fundId = "circle-1",
                memberDocId = "FC-001",
                memberEmail = "kawsar@example.com",
                memberName = "Ahmed, Kawsar",
                amount = 150000L,
                depositDate = 1700001000000L,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                note = "Tranche 2"
            ),
            aDeposit(
                id = "dep-3",
                fundId = "circle-1",
                memberDocId = "FC-002",
                memberEmail = "tariqul@example.com",
                memberName = "Tariqul Islam",
                amount = 200000L,
                depositDate = 1700002000000L,
                paymentMethod = PaymentMethod.MOBILE_BANKING,
                note = "Contribution"
            )
        )

        val csv = generator.generateMemberStatementCsv(members, deposits)

        assertThat(csv.startsWith(LedgerCsvGenerator.UTF8_BOM)).isTrue()
        assertThat(csv).contains("Member ID,Name,Email,Total Contributed,Deposit Count,Status")
        // Escaped name with comma: "Ahmed, Kawsar"
        assertThat(csv).contains("\"Ahmed, Kawsar\",kawsar@example.com,300000,2,ACTIVE")
        // Escaped name with internal quotes: "Tariqul ""Invest"" Islam"
        assertThat(csv).contains("\"Tariqul \"\"Invest\"\" Islam\",tariqul@example.com,200000,1,ACTIVE")
    }

    @Test
    fun `generateDepositHistoryCsv handles active and reversed transactions`() {
        val deposits = listOf(
            aDeposit(
                id = "dep-1",
                fundId = "circle-1",
                memberDocId = "FC-001",
                memberEmail = "kawsar@example.com",
                memberName = "Kawsar Ahmed",
                amount = 50000L,
                depositDate = 1700000000000L,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                note = "Payment note, with comma",
                isReversed = false
            ),
            aDeposit(
                id = "dep-2",
                fundId = "circle-1",
                memberDocId = "FC-002",
                memberEmail = "tariqul@example.com",
                memberName = "Tariqul Islam",
                amount = 25000L,
                depositDate = 1700010000000L,
                paymentMethod = PaymentMethod.CASH,
                note = "Voided entry",
                isReversed = true,
                reversal = Reversal(
                    reason = "Duplicate bank voucher entry",
                    reversedAt = 1700020000000L,
                    reversedBy = "admin@example.com"
                )
            )
        )

        val csv = generator.generateDepositHistoryCsv(deposits)

        assertThat(csv.startsWith(LedgerCsvGenerator.UTF8_BOM)).isTrue()
        assertThat(csv).contains("Deposit ID,Date,Member ID,Member Name,Member Email,Amount,Payment Method,Note,Status,Void Reason")
        // A row that was not reversed has POSTED status and an empty Void Reason column
        assertThat(csv).contains("dep-1")
        assertThat(csv).contains("POSTED")
        assertThat(csv).contains("\"Payment note, with comma\"")

        // A reversed row has REVERSED status, its original whole-integer amount (Invariant 4) and its reason
        assertThat(csv).contains("dep-2")
        assertThat(csv).contains("25000")
        assertThat(csv).contains("REVERSED")
        assertThat(csv).contains("Duplicate bank voucher entry")
    }

    @Test
    fun `generateExpenseHistoryCsv includes reversed expenses and proper column headers`() {
        val expenses = listOf(
            anExpense(
                id = "exp-1",
                fundId = "circle-1",
                amount = 12000L,
                expenseDate = 1700000000000L,
                category = ExpenseCategory.LEGAL_AND_DOCUMENTATION,
                description = "Notary fees",
                paymentMethod = PaymentMethod.CASH,
                paidBy = "Kawsar Ahmed",
                createdBy = "user-1",
                creatorEmail = "admin@example.com",
                isReversed = false
            ),
            anExpense(
                id = "exp-2",
                fundId = "circle-1",
                amount = 8500L,
                expenseDate = 1700010000000L,
                category = ExpenseCategory.OFFICE_AND_ADMINISTRATION,
                description = "Office supplies",
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                paidBy = "Tariqul Islam",
                createdBy = "user-1",
                creatorEmail = "admin@example.com",
                isReversed = true,
                reversal = Reversal(
                    reason = "Duplicate vendor invoice",
                    reversedAt = 1700020000000L,
                    reversedBy = "admin@example.com"
                )
            )
        )

        val csv = generator.generateExpenseHistoryCsv(expenses)

        assertThat(csv.startsWith(LedgerCsvGenerator.UTF8_BOM)).isTrue()
        assertThat(csv).contains("Expense ID,Date,Category,Description,Amount,Payment Method,Paid By,Creator Email,Status,Void Reason")
        assertThat(csv).contains("exp-1")
        assertThat(csv).contains("LEGAL_AND_DOCUMENTATION")
        assertThat(csv).contains("12000")
        assertThat(csv).contains("POSTED")

        assertThat(csv).contains("exp-2")
        assertThat(csv).contains("8500")
        assertThat(csv).contains("REVERSED")
        assertThat(csv).contains("Duplicate vendor invoice")
    }

    @Test
    fun `generateDepositHistoryCsv respects custom TimeZone parameter`() {
        // Timestamp for 2026-11-20 00:00:00 UTC = 1795132800000L
        val timestampUtcMidnight = 1795132800000L
        val deposits = listOf(
            aDeposit(
                id = "dep-tz",
                fundId = "circle-1",
                memberDocId = "FC-001",
                memberEmail = "kawsar@example.com",
                memberName = "Kawsar Ahmed",
                amount = 50000L,
                depositDate = timestampUtcMidnight,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                note = null,
                isReversed = false
            )
        )

        val csvUtc = generator.generateDepositHistoryCsv(deposits, timeZone = java.util.TimeZone.getTimeZone("UTC"))
        assertThat(csvUtc).contains("2026-11-20")
    }

    @Test
    fun `generateMemberStatementCsv accurately counts deposits when deposit memberId matches userId`() {
        val member = aMember(
            memberDocId = "auth-uid-123",
            memberCode = "FC-099",
            name = "Test Member",
            email = "test@example.com",
            role = MemberRole.MEMBER,
            status = MemberStatus.ACTIVE,
            totalContributed = 100000L,
            joinedAt = 1700000000000L,
            lastActiveAt = 1700000000000L
        )

        // Deposit stored with userId as memberId (as written by NewEntryViewModel)
        val deposits = listOf(
            aDeposit(
                id = "dep-1",
                fundId = "circle-1",
                memberDocId = "auth-uid-123",
                memberEmail = "test@example.com",
                memberName = "Test Member (FC-099)",
                amount = 50000L,
                depositDate = 1700000000000L,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                note = null,
                isReversed = false
            ),
            aDeposit(
                id = "dep-2",
                fundId = "circle-1",
                memberDocId = "auth-uid-123",
                memberEmail = "test@example.com",
                memberName = "Test Member (FC-099)",
                amount = 50000L,
                depositDate = 1700001000000L,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                note = null,
                isReversed = false
            )
        )

        val csv = generator.generateMemberStatementCsv(listOf(member), deposits)
        // Verify deposit count is 2 (not 0)
        assertThat(csv).contains("FC-099,Test Member,test@example.com,100000,2,ACTIVE")
    }

    @Test
    fun `generateDepositHistoryCsv resolves raw userId to FC display identifier when members are provided`() {
        val member = aMember(
            memberDocId = "auth-uid-123",
            memberCode = "FC-099",
            name = "Test Member",
            email = "test@example.com",
            role = MemberRole.MEMBER,
            status = MemberStatus.ACTIVE,
            totalContributed = 100000L,
            joinedAt = 1700000000000L,
            lastActiveAt = 1700000000000L
        )

        val deposits = listOf(
            aDeposit(
                id = "dep-1",
                fundId = "circle-1",
                memberDocId = "auth-uid-123",
                memberEmail = "test@example.com",
                memberName = "Test Member",
                amount = 50000L,
                depositDate = 1700000000000L,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                note = null,
                isReversed = false
            )
        )

        val csv = generator.generateDepositHistoryCsv(deposits, members = listOf(member))
        // Verify FC-099 appears as Member ID instead of raw auth-uid-123
        assertThat(csv).contains("dep-1")
        assertThat(csv).contains("FC-099")
    }

    @Test
    fun `escapeCsv handles special characters properly`() {
        assertThat(generator.escapeCsv("Simple Text")).isEqualTo("Simple Text")
        assertThat(generator.escapeCsv("Text, with comma")).isEqualTo("\"Text, with comma\"")
        assertThat(generator.escapeCsv("Text with \"quotes\"")).isEqualTo("\"Text with \"\"quotes\"\"\"")
        assertThat(generator.escapeCsv("Text\nwith newline")).isEqualTo("\"Text\nwith newline\"")
    }

    @Test
    fun `escapeCsv neutralizes fields that a spreadsheet would run as a formula`() {
        assertThat(generator.escapeCsv("=1+1")).isEqualTo("\"'=1+1\"")
        assertThat(generator.escapeCsv("+8801700000000")).isEqualTo("\"'+8801700000000\"")
        assertThat(generator.escapeCsv("-2+3")).isEqualTo("\"'-2+3\"")
        assertThat(generator.escapeCsv("@SUM(A1)")).isEqualTo("\"'@SUM(A1)\"")
        assertThat(generator.escapeCsv("\t=1")).isEqualTo("\"'\t=1\"")
        assertThat(generator.escapeCsv("\r=1")).isEqualTo("\"'\r=1\"")
        assertThat(generator.escapeCsv("=HYPERLINK(\"http://x\",\"a\")"))
            .isEqualTo("\"'=HYPERLINK(\"\"http://x\"\",\"\"a\"\")\"")
    }

    @Test
    fun `escapeCsv leaves text that only contains formula characters later on unchanged`() {
        assertThat(generator.escapeCsv("")).isEqualTo("")
        assertThat(generator.escapeCsv("a=b")).isEqualTo("a=b")
        assertThat(generator.escapeCsv("user@example.com")).isEqualTo("user@example.com")
        assertThat(generator.escapeCsv("2026-11-26")).isEqualTo("2026-11-26")
    }

    @Test
    fun `generateDepositHistoryCsv writes a formula-looking note as inert text`() {
        val deposit = aDeposit(
            id = "dep-1",
            fundId = "circle-1",
            memberDocId = "FC-001",
            memberEmail = "kawsar@example.com",
            memberName = "@evil",
            amount = 500L,
            depositDate = 1700000000000L,
            paymentMethod = PaymentMethod.CASH,
            note = "=HYPERLINK(\"http://x\",\"click\")",
            isReversed = false
        )

        val csv = generator.generateDepositHistoryCsv(listOf(deposit))
        val dataRow = csv.lines()[1]

        assertThat(dataRow).contains(",\"'@evil\",")
        assertThat(dataRow).contains(",\"'=HYPERLINK(\"\"http://x\"\",\"\"click\"\")\",")
        assertThat(dataRow).doesNotContain(",=")
        assertThat(dataRow).doesNotContain(",@")
    }

    @Test
    fun `generateMonthlySummaryCsv keeps a negative net change numeric`() {
        val report = MonthlyFinancialReport(
            circleName = "Green Valley Property, LLC",
            currency = Currency.BDT,
            periodDisplay = "November 2026",
            openingBalance = 10_000L,
            totalDeposits = 1_000L,
            totalExpenses = 6_000L,
            netChange = -5_000L,
            closingBalance = 5_000L,
            transactionCount = 2
        )

        val csv = generator.generateMonthlySummaryCsv(sampleCircle, report)

        assertThat(csv).contains("November 2026,10000,1000,6000,-5000,5000")
    }
}
