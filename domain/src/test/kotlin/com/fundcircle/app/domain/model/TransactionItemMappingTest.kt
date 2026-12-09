package com.fundcircle.app.domain.model

import com.fundcircle.app.testutil.aDeposit
import com.fundcircle.app.testutil.anExpense
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TransactionItemMappingTest {

    private val deposit = aDeposit(
        id = "d1", fundId = "f1", memberDocId = "m1", memberEmail = "na@x.com", memberName = "Nasrin Akter",
        amount = 10_000L, depositDate = 900L, paymentMethod = PaymentMethod.BANK_TRANSFER, note = "First part",
        createdAt = 1_000L, isPendingSync = true
    )

    private val expense = anExpense(
        id = "e1", fundId = "f1", amount = 8_500L, expenseDate = 800L, category = ExpenseCategory.LEGAL_AND_DOCUMENTATION,
        description = "Land survey fee", paymentMethod = PaymentMethod.CASH, paidBy = "Rahim",
        createdBy = "admin", creatorEmail = "admin@x.com", createdAt = 1_100L
    )

    @Test
    fun deposit_toTransactionItem() {
        val item = deposit.toTransactionItem()
        assertThat(item.id).isEqualTo("d1")
        assertThat(item.fundId).isEqualTo("f1")
        assertThat(item.title).isEqualTo("Nasrin Akter")
        assertThat(item.timestamp).isEqualTo(900L)
        assertThat(item.amount).isEqualTo(10_000L)
        assertThat(item.memberEmail).isEqualTo("na@x.com")
        assertThat(item.note).isEqualTo("First part")
        assertThat(item.paymentMethod).isEqualTo(PaymentMethod.BANK_TRANSFER)
        assertThat(item.isExpense).isFalse()
        assertThat(item.createdAt).isEqualTo(1_000L)
        assertThat(item.isPendingSync).isTrue()
        assertThat(item.category).isNull()
    }

    @Test
    fun expense_toTransactionItem() {
        val item = expense.toTransactionItem()
        assertThat(item.title).isEqualTo("Land survey fee")
        assertThat(item.timestamp).isEqualTo(800L)
        assertThat(item.category).isEqualTo(ExpenseCategory.LEGAL_AND_DOCUMENTATION)
        assertThat(item.paidBy).isEqualTo("Rahim")
        assertThat(item.isExpense).isTrue()
        assertThat(item.createdAt).isEqualTo(1_100L)
        assertThat(item.memberEmail).isNull()
        assertThat(item.note).isNull()
    }

    @Test
    fun expense_blankPaidBy_isNull() {
        assertThat(expense.copy(paidBy = "  ").toTransactionItem().paidBy).isNull()
    }

    @Test
    fun reversed_carriesReasonAndTime() {
        val item = expense.copy(isReversed = true, reversal = Reversal("Entered twice", 5_000L, "a@x.com")).toTransactionItem()
        assertThat(item.isReversed).isTrue()
        assertThat(item.reversalReason).isEqualTo("Entered twice")
        assertThat(item.reversedAt).isEqualTo(5_000L)
    }

    @Test
    fun notReversed_dropsStrayReversalData() {
        val item = deposit.copy(isReversed = false, reversal = Reversal("x", 5_000L, "a@x.com")).toTransactionItem()
        assertThat(item.reversalReason).isNull()
        assertThat(item.reversedAt).isNull()
    }

    @Test
    fun reversed_withBlankReason_hasNoReason() {
        val item = deposit.copy(isReversed = true, reversal = Reversal("  ", 5_000L, "a@x.com")).toTransactionItem()
        assertThat(item.isReversed).isTrue()
        assertThat(item.reversalReason).isNull()
        assertThat(item.reversedAt).isEqualTo(5_000L)
    }

    @Test
    fun reversed_withUnknownTime_hasNoReversedAt() {
        // toDomain() stores a missing voidedAt as 0; a row shows no reversal time rather than 1 Jan 1970.
        val item = expense.copy(isReversed = true, reversal = Reversal("Entered twice", 0L, "a@x.com")).toTransactionItem()
        assertThat(item.isReversed).isTrue()
        assertThat(item.reversedAt).isNull()
    }

    @Test
    fun deposit_titleDropsMemberIdSuffix() {
        assertThat(deposit.copy(memberName = "Nasrin Akter (FC-004)").toTransactionItem().title).isEqualTo("Nasrin Akter")
    }

    @Test
    fun blankNote_isNull() {
        assertThat(deposit.copy(note = " ").toTransactionItem().note).isNull()
    }
}
