package com.fundcircle.app.presentation.screens.detail

import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.Expense
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.model.VoidMetadata
import com.fundcircle.app.presentation.common.MoneyDirection
import com.fundcircle.app.presentation.common.RelativeDate
import com.fundcircle.app.presentation.common.asUiText
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class EntryFactsTest {

    private val zone = TimeZone.getTimeZone("Asia/Dhaka")
    private val locale = Locale.UK
    private fun at(month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long =
        Calendar.getInstance(zone).apply { clear(); set(2026, month - 1, day, hour, minute) }.timeInMillis

    private val now = at(11, 30, hour = 18)

    private fun member(name: String, email: String): CircleMember = mockk(relaxed = true) {
        every { this@mockk.name } returns name
        every { this@mockk.email } returns email
    }

    private val members = listOf(member("Kawsar Ahmed", "admin@x.com"), member("Nasrin Akter", "na@x.com"))

    private val deposit = Deposit(
        id = "d1", fundId = "f1", memberId = "m1", memberEmail = "na@x.com", memberName = "Nasrin Akter",
        amount = 10_000L, depositDate = at(11, 24), paymentMethod = PaymentMethod.BANK_TRANSFER, note = "First part",
        createdAt = at(11, 30, hour = 15, minute = 45)
    )

    private val expense = Expense(
        id = "e1", fundId = "f1", amount = 8_500L, expenseDate = at(11, 28), category = ExpenseCategory.LEGAL_AND_DOCUMENTATION,
        description = "Land survey fee", paymentMethod = PaymentMethod.CASH, paidBy = "Rahim",
        createdBy = "admin-uid", creatorEmail = "ADMIN@x.com", createdAt = at(11, 28, hour = 9, minute = 5)
    )

    private fun build(d: Deposit) = EntryFacts.build(d, members, Currency.BDT, now, zone, locale)
    private fun build(e: Expense) = EntryFacts.build(e, members, Currency.BDT, now, zone, locale)
    private fun date(t: Long) = RelativeDate.format(t, now, zone, locale)
    private fun dateTime(t: Long, time: String) = UiText.StringResource(R.string.entry_fact_date_time, date(t), time)

    @Test
    fun deposit_factsInOrder() {
        val facts = build(deposit).facts
        assertThat(facts.map { it.label }).containsExactly(
            R.string.entry_fact_from, R.string.entry_fact_date, R.string.entry_fact_method,
            R.string.entry_fact_note, R.string.entry_fact_recorded_on
        ).inOrder()
        assertThat(facts.map { it.value }).containsExactly(
            UiText.DynamicString("Nasrin Akter"), date(deposit.depositDate), PaymentMethod.BANK_TRANSFER.asUiText(),
            UiText.DynamicString("First part"), dateTime(deposit.createdAt, "15:45")
        ).inOrder()
    }

    @Test
    fun facts_fromDropsMemberIdSuffix() {
        val content = build(deposit.copy(memberName = "Nasrin Akter (FC-004)", memberEmail = "other@x.com"))
        assertThat(content.facts.first().value).isEqualTo(UiText.DynamicString("Nasrin Akter"))
        assertThat(content.summary).isEqualTo(UiText.StringResource(R.string.entry_summary_deposit, "Nasrin Akter"))
    }

    @Test
    fun deposit_withoutNote_hidesNote() {
        assertThat(build(deposit.copy(note = " ")).facts.map { it.label }).doesNotContain(R.string.entry_fact_note)
    }

    @Test
    fun expense_factsInOrder() {
        val facts = build(expense).facts
        assertThat(facts.map { it.label }).containsExactly(
            R.string.entry_fact_what_for, R.string.entry_fact_category, R.string.entry_fact_date, R.string.entry_fact_method,
            R.string.entry_fact_paid_by, R.string.entry_fact_recorded_by, R.string.entry_fact_recorded_on
        ).inOrder()
        assertThat(facts.map { it.value }).containsExactly(
            UiText.DynamicString("Land survey fee"), ExpenseCategory.LEGAL_AND_DOCUMENTATION.asUiText(), date(expense.expenseDate),
            PaymentMethod.CASH.asUiText(), UiText.DynamicString("Rahim"), UiText.DynamicString("Kawsar Ahmed"),
            dateTime(expense.createdAt, "09:05")
        ).inOrder()
    }

    @Test
    fun expense_withoutPaidBy_hidesPaidBy() {
        assertThat(build(expense.copy(paidBy = "")).facts.map { it.label }).doesNotContain(R.string.entry_fact_paid_by)
    }

    @Test
    fun facts_withoutCreatedAt_hideRecordedOn() {
        assertThat(build(deposit.copy(createdAt = 0L)).facts.map { it.label }).doesNotContain(R.string.entry_fact_recorded_on)
        assertThat(build(expense.copy(createdAt = 0L)).facts.map { it.label }).doesNotContain(R.string.entry_fact_recorded_on)
    }

    @Test
    fun facts_expenseWithoutRecorder_hidesRecordedBy() {
        assertThat(build(expense.copy(creatorEmail = " ")).facts.map { it.label }).doesNotContain(R.string.entry_fact_recorded_by)
    }

    @Test
    fun deposits_haveNoRecordedBy() {
        assertThat(build(deposit).facts.map { it.label }).doesNotContain(R.string.entry_fact_recorded_by)
    }

    @Test
    fun recordedBy_showsTheMembersName_elseTheEmail() {
        val unknown = build(expense.copy(creatorEmail = "former@x.com")).facts.single { it.label == R.string.entry_fact_recorded_by }
        assertThat(unknown.value).isEqualTo(UiText.DynamicString("former@x.com"))
    }

    @Test
    fun reversed_hasReasonByAndOn() {
        val reversed = build(expense.copy(isVoid = true, voidMetadata = VoidMetadata("Entered twice", at(11, 29, hour = 8), "na@x.com")))
        assertThat(reversed.isReversed).isTrue()
        assertThat(reversed.reversal.map { it.label }).containsExactly(
            R.string.entry_fact_reason, R.string.entry_fact_reversed_by, R.string.entry_fact_reversed_on
        ).inOrder()
        assertThat(reversed.reversal.map { it.value }).containsExactly(
            UiText.DynamicString("Entered twice"), UiText.DynamicString("Nasrin Akter"), dateTime(at(11, 29, hour = 8), "08:00")
        ).inOrder()
    }

    @Test
    fun reversed_withoutTime_hidesReversedOn() {
        val reversed = build(deposit.copy(isVoid = true, voidMetadata = VoidMetadata("Wrong member", 0L, "admin@x.com")))
        assertThat(reversed.reversal.map { it.label }).containsExactly(R.string.entry_fact_reason, R.string.entry_fact_reversed_by).inOrder()
    }

    @Test
    fun notReversed_hasNoReversalFacts() {
        assertThat(build(deposit).reversal).isEmpty()
        assertThat(build(deposit).isReversed).isFalse()
    }

    @Test
    fun summary_andSignedAmount() {
        val d = build(deposit)
        assertThat(d.summary).isEqualTo(UiText.StringResource(R.string.entry_summary_deposit, "Nasrin Akter"))
        assertThat(d.amount).isEqualTo("+৳10,000")
        assertThat(d.direction).isEqualTo(MoneyDirection.In)
        assertThat(d.entryId).isEqualTo("d1")

        val e = build(expense)
        assertThat(e.summary).isEqualTo(UiText.StringResource(R.string.entry_summary_expense, "Land survey fee"))
        assertThat(e.amount).isEqualTo("−৳8,500")
        assertThat(e.direction).isEqualTo(MoneyDirection.Out)
    }

    @Test
    fun pendingSync_isCarried() {
        assertThat(build(deposit.copy(isPendingSync = true)).isPendingSync).isTrue()
    }
}
