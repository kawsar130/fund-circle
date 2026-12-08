package com.fundcircle.app.domain.model

/** A deposit as a list item, read the same way as the items Home builds from documents. */
fun Deposit.toTransactionItem(): TransactionItem = TransactionItem(
    id = id,
    fundId = fundId,
    isExpense = false,
    title = MemberNames.display(memberName).ifBlank { memberEmail },
    amount = amount,
    timestamp = depositDate,
    paymentMethod = paymentMethod,
    isReversed = isReversed,
    reversalReason = reversal?.reason?.takeIf { isReversed && it.isNotBlank() },
    isPendingSync = isPendingSync,
    memberEmail = memberEmail.takeIf { it.isNotBlank() },
    createdAt = createdAt,
    reversedAt = reversal?.reversedAt?.takeIf { isReversed },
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
    reversalReason = reversal?.reason?.takeIf { isReversed && it.isNotBlank() },
    isPendingSync = isPendingSync,
    paidBy = paidBy.takeIf { it.isNotBlank() },
    createdAt = createdAt,
    reversedAt = reversal?.reversedAt?.takeIf { isReversed }
)
