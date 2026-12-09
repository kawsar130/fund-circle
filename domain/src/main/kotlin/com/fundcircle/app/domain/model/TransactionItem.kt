package com.fundcircle.app.domain.model

/**
 * Unified ledger item representing a transaction for Home's recent entries and Activity.
 * Invariant 1: Financial amounts are 64-bit Long integers >= 1. Zero Double or Float.
 * Invariant 4: isReversed marks reversed transactions without deleting them.
 */
data class TransactionItem(
    val id: String,
    val fundId: String,
    val isExpense: Boolean,
    val title: String,
    val amount: Long,
    val timestamp: Long,
    val paymentMethod: PaymentMethod,
    val isReversed: Boolean,
    val category: ExpenseCategory? = null,
    /** Reason typed when the transaction was reversed; null unless [isReversed]. */
    val reversalReason: String? = null,
    /** True while the write exists only on this device and the server has not acknowledged it (Invariant 5). */
    val isPendingSync: Boolean = false,
    /** Deposits only: the contributing member's email, used to show the signed-in member's own entries as "You". */
    val memberEmail: String? = null,
    /** Expenses only: who paid, when recorded; null when blank. */
    val paidBy: String? = null,
    /** When the entry was saved (device time of the writer); 0 for entries saved before this was recorded. */
    val createdAt: Long = 0L,
    /** When the entry was reversed; null unless [isReversed]. */
    val reversedAt: Long? = null,
    /** Deposits only: the note typed with the deposit; null when blank. */
    val note: String? = null
)
