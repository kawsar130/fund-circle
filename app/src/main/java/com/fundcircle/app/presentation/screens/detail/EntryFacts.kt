package com.fundcircle.app.presentation.screens.detail

import androidx.annotation.StringRes
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.Expense
import com.fundcircle.app.domain.model.MemberNames
import com.fundcircle.app.domain.model.VoidMetadata
import com.fundcircle.app.presentation.common.MoneyDirection
import com.fundcircle.app.presentation.common.MoneyText
import com.fundcircle.app.presentation.common.RelativeDate
import com.fundcircle.app.presentation.common.asUiText
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.TimeZone

/** One row of facts on Entry: a label and its value. */
data class EntryFact(@StringRes val label: Int, val value: UiText)

/** Everything Entry shows about one deposit or expense (spec 6.5). */
data class EntryFactsContent(
    val amount: String,
    val direction: MoneyDirection,
    val isReversed: Boolean,
    val isPendingSync: Boolean,
    val summary: UiText,
    val facts: List<EntryFact>,
    val reversal: List<EntryFact>,
    val entryId: String
)

object EntryFacts {

    fun build(
        deposit: Deposit,
        members: List<CircleMember>,
        currency: Currency,
        now: Long,
        zone: TimeZone,
        locale: Locale
    ): EntryFactsContent {
        val from = MemberNames.display(deposit.memberName).ifBlank { deposit.memberEmail }
        val dates = Dates(now, zone, locale)
        return EntryFactsContent(
            amount = MoneyText.signed(deposit.amount, currency, MoneyDirection.In),
            direction = MoneyDirection.In,
            isReversed = deposit.isVoid,
            isPendingSync = deposit.isPendingSync,
            summary = UiText.StringResource(R.string.entry_summary_deposit, from),
            facts = listOfNotNull(
                EntryFact(R.string.entry_fact_from, UiText.DynamicString(from)),
                EntryFact(R.string.entry_fact_date, dates.day(deposit.depositDate)),
                EntryFact(R.string.entry_fact_method, deposit.paymentMethod.asUiText()),
                deposit.note?.takeIf { it.isNotBlank() }?.let { EntryFact(R.string.entry_fact_note, UiText.DynamicString(it)) },
                recordedOn(deposit.createdAt, dates)
            ),
            reversal = reversal(deposit.isVoid, deposit.voidMetadata, members, dates),
            entryId = deposit.id
        )
    }

    fun build(
        expense: Expense,
        members: List<CircleMember>,
        currency: Currency,
        now: Long,
        zone: TimeZone,
        locale: Locale
    ): EntryFactsContent {
        val dates = Dates(now, zone, locale)
        return EntryFactsContent(
            amount = MoneyText.signed(expense.amount, currency, MoneyDirection.Out),
            direction = MoneyDirection.Out,
            isReversed = expense.isVoid,
            isPendingSync = expense.isPendingSync,
            summary = UiText.StringResource(R.string.entry_summary_expense, expense.description),
            facts = listOfNotNull(
                EntryFact(R.string.entry_fact_what_for, UiText.DynamicString(expense.description)),
                EntryFact(R.string.entry_fact_category, expense.category.asUiText()),
                EntryFact(R.string.entry_fact_date, dates.day(expense.expenseDate)),
                EntryFact(R.string.entry_fact_method, expense.paymentMethod.asUiText()),
                expense.paidBy.takeIf { it.isNotBlank() }?.let { EntryFact(R.string.entry_fact_paid_by, UiText.DynamicString(it)) },
                expense.creatorEmail.takeIf { it.isNotBlank() }?.let { EntryFact(R.string.entry_fact_recorded_by, personName(it, members)) },
                recordedOn(expense.createdAt, dates)
            ),
            reversal = reversal(expense.isVoid, expense.voidMetadata, members, dates),
            entryId = expense.id
        )
    }

    private fun recordedOn(createdAt: Long, dates: Dates): EntryFact? =
        createdAt.takeIf { it > 0L }?.let { EntryFact(R.string.entry_fact_recorded_on, dates.dayAndTime(it)) }

    private fun reversal(isVoid: Boolean, metadata: VoidMetadata?, members: List<CircleMember>, dates: Dates): List<EntryFact> {
        if (!isVoid || metadata == null) return emptyList()
        return listOfNotNull(
            EntryFact(R.string.entry_fact_reason, UiText.DynamicString(metadata.reason)),
            metadata.voidedBy.takeIf { it.isNotBlank() }?.let { EntryFact(R.string.entry_fact_reversed_by, personName(it, members)) },
            metadata.voidedAt.takeIf { it > 0L }?.let { EntryFact(R.string.entry_fact_reversed_on, dates.dayAndTime(it)) }
        )
    }

    /** The member's name when the stored email matches one, otherwise the email as stored. */
    private fun personName(email: String, members: List<CircleMember>): UiText = UiText.DynamicString(
        members.firstOrNull { it.email.equals(email, ignoreCase = true) }?.name?.takeIf { it.isNotBlank() } ?: email
    )

    private class Dates(private val now: Long, private val zone: TimeZone, private val locale: Locale) {
        private val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).withZone(zone.toZoneId())

        fun day(timestamp: Long): UiText = RelativeDate.format(timestamp, now, zone, locale)

        /** "Today at 15:45". */
        fun dayAndTime(timestamp: Long): UiText =
            UiText.StringResource(R.string.entry_fact_date_time, day(timestamp), time.format(Instant.ofEpochMilli(timestamp)))
    }
}
