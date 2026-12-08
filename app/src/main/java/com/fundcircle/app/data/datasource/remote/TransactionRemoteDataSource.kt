package com.fundcircle.app.data.datasource.remote

import com.fundcircle.app.data.dto.DepositDto
import com.fundcircle.app.data.dto.ExpenseDto
import com.fundcircle.app.domain.model.WriteStatus
import kotlinx.coroutines.flow.Flow

/**
 * Remote data source contract for observing transactions from Firestore subcollections.
 * Invariant 3: Subcollection isolation under /funds/{fundId}/...
 */
interface TransactionRemoteDataSource {
    fun observeRecentDeposits(fundId: String, limit: Int = 5): Flow<List<DepositDto>>
    fun observeRecentExpenses(fundId: String, limit: Int = 5): Flow<List<ExpenseDto>>

    /**
     * Deposits whose [field] (the CREATED_AT or VOIDED_AT field of FirestoreSchema.Entry) is later than [since], newest first,
     * at most [limit]. One field each, so Firestore's automatic single-field index serves it.
     */
    fun observeDepositsChangedSince(fundId: String, field: String, since: Long, limit: Int): Flow<List<DepositDto>>

    /** The expense counterpart of [observeDepositsChangedSince]. */
    fun observeExpensesChangedSince(fundId: String, field: String, since: Long, limit: Int): Flow<List<ExpenseDto>>
    fun observeDeposits(fundId: String): Flow<List<DepositDto>>
    fun observeExpenses(fundId: String): Flow<List<ExpenseDto>>
    fun observeDeposit(fundId: String, depositId: String): Flow<DepositDto?>
    fun observeExpense(fundId: String, expenseId: String): Flow<ExpenseDto?>
    suspend fun recordDeposit(fundId: String, deposit: DepositDto): Result<WriteStatus>
    suspend fun recordExpense(fundId: String, expense: ExpenseDto): Result<WriteStatus>
    suspend fun reverseEntry(
        fundId: String,
        isExpense: Boolean,
        transactionId: String,
        originalAmount: Long,
        reversalReason: String,
        adminEmail: String
    ): Result<WriteStatus>
}
