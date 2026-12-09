package com.fundcircle.app.domain.model

/*
 * The one way to build a list row. Every row, on Home, in Activity and on a member's page, comes
 * from a domain model, and a domain model comes only from the DTO's validating `toDomain()`, so a
 * row never shows an amount below 1 (Invariant 1).
 *
 * Reversal details show only on a reversed entry: a blank reason is no reason, and an unknown
 * reversal time (0) is no time.
 */

/** A deposit as a list item. */
fun Deposit.toTransactionItem(): TransactionItem = TransactionItem(
    id = id,
    fundId = fundId,
    isExpense = false,
    title = MemberNames.display(memberName).ifBlank { memberEmail },
    amount = amount,
    timestamp = depositDate,
    paymentMethod = paymentMethod,
    isReversed = isReversed,
    reversalReason = reversalReasonIfReversed(isReversed, reversal),
    isPendingSync = isPendingSync,
    memberEmail = memberEmail.takeIf { it.isNotBlank() },
    createdAt = createdAt,
    reversedAt = reversedAtIfReversed(isReversed, reversal),
    note = note?.takeIf { it.isNotBlank() }
)

/** An expense as a list item. */
fun Expense.toTransactionItem(): TransactionItem = TransactionItem(
    id = id,
    fundId = fundId,
    isExpense = true,
    title = description,
    amount = amount,
    timestamp = expenseDate,
    paymentMethod = paymentMethod,
    isReversed = isReversed,
    category = category,
    reversalReason = reversalReasonIfReversed(isReversed, reversal),
    isPendingSync = isPendingSync,
    paidBy = paidBy.takeIf { it.isNotBlank() },
    createdAt = createdAt,
    reversedAt = reversedAtIfReversed(isReversed, reversal)
)

private fun reversalReasonIfReversed(isReversed: Boolean, reversal: Reversal?): String? =
    reversal?.reason?.takeIf { isReversed && it.isNotBlank() }

private fun reversedAtIfReversed(isReversed: Boolean, reversal: Reversal?): Long? =
    reversal?.reversedAt?.takeIf { isReversed && it > 0L }
