package com.fundcircle.app.data.repository

import android.util.Log
import com.fundcircle.app.core.common.IoDispatcher
import com.fundcircle.app.data.datasource.remote.TransactionRemoteDataSource
import com.fundcircle.app.data.datasource.remote.FirestoreSchema
import com.fundcircle.app.data.dto.DepositDto
import com.fundcircle.app.data.dto.ExpenseDto
import com.fundcircle.app.data.dto.toDomain
import com.fundcircle.app.data.dto.toDto
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.Expense
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.TransactionItem
import com.fundcircle.app.domain.model.WriteStatus
import com.fundcircle.app.domain.model.toTransactionItem
import com.fundcircle.app.domain.repository.TransactionRepository
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val transactionRemoteDataSource: TransactionRemoteDataSource,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : TransactionRepository {

    override fun observeRecentTransactions(fundId: String, limit: Int): Flow<List<TransactionItem>> =
        combine(
            transactionRemoteDataSource.observeRecentDeposits(fundId, limit),
            transactionRemoteDataSource.observeRecentExpenses(fundId, limit)
        ) { deposits, expenses ->
            val depositItems = deposits.mapNotNull { it.toValidDomain()?.toTransactionItem() }
            val expenseItems = expenses.mapNotNull { it.toValidDomain()?.toTransactionItem() }
            (depositItems + expenseItems)
                .sortedWith(compareByDescending<TransactionItem> { it.timestamp }.thenByDescending { it.id })
                .take(limit)
        }.catch { e ->
            throw e.toDomainError()
        }.flowOn(ioDispatcher)

    override fun observeEntriesChangedSince(fundId: String, since: Long, limit: Int): Flow<List<TransactionItem>> =
        combine(
            transactionRemoteDataSource.observeDepositsChangedSince(fundId, FirestoreSchema.Entry.CREATED_AT, since, limit),
            transactionRemoteDataSource.observeDepositsChangedSince(fundId, FirestoreSchema.Entry.VOIDED_AT, since, limit),
            transactionRemoteDataSource.observeExpensesChangedSince(fundId, FirestoreSchema.Entry.CREATED_AT, since, limit),
            transactionRemoteDataSource.observeExpensesChangedSince(fundId, FirestoreSchema.Entry.VOIDED_AT, since, limit)
        ) { depositsCreated, depositsReversed, expensesCreated, expensesReversed ->
            val deposits = (depositsCreated + depositsReversed).mapNotNull { it.toValidDomain()?.toTransactionItem() }
            val expenses = (expensesCreated + expensesReversed).mapNotNull { it.toValidDomain()?.toTransactionItem() }
            (deposits + expenses)
                .distinctBy { it.isExpense to it.id }
                .sortedWith(compareByDescending<TransactionItem> { maxOf(it.createdAt, it.reversedAt ?: 0L) }.thenByDescending { it.id })
                .take(limit)
        }.catch { e ->
            throw e.toDomainError()
        }.flowOn(ioDispatcher)

    override fun observeDeposits(fundId: String): Flow<List<Deposit>> =
        transactionRemoteDataSource.observeDeposits(fundId)
            .map { dtos -> dtos.mapNotNull { it.toValidDomain() } }
            .catch { e -> throw e.toDomainError() }
            .flowOn(ioDispatcher)

    override fun observeExpenses(fundId: String): Flow<List<Expense>> =
        transactionRemoteDataSource.observeExpenses(fundId)
            .map { dtos -> dtos.mapNotNull { it.toValidDomain() } }
            .catch { e -> throw e.toDomainError() }
            .flowOn(ioDispatcher)

    override fun observeDeposit(fundId: String, depositId: String): Flow<Deposit?> =
        transactionRemoteDataSource.observeDeposit(fundId, depositId)
            .map { dto -> dto?.toValidDomain() }
            .catch { e -> throw e.toDomainError() }
            .flowOn(ioDispatcher)

    override fun observeExpense(fundId: String, expenseId: String): Flow<Expense?> =
        transactionRemoteDataSource.observeExpense(fundId, expenseId)
            .map { dto -> dto?.toValidDomain() }
            .catch { e -> throw e.toDomainError() }
            .flowOn(ioDispatcher)

    override suspend fun recordDeposit(fundId: String, deposit: Deposit): Result<WriteStatus> =
        withContext(ioDispatcher) {
            transactionRemoteDataSource.recordDeposit(fundId, deposit.toDto()).fold(
                onSuccess = { Result.success(it) },
                onFailure = { Result.failure(it.toDomainError()) }
            )
        }

    override suspend fun recordExpense(fundId: String, expense: Expense): Result<WriteStatus> =
        withContext(ioDispatcher) {
            transactionRemoteDataSource.recordExpense(fundId, expense.toDto()).fold(
                onSuccess = { Result.success(it) },
                onFailure = { Result.failure(it.toDomainError()) }
            )
        }

    override suspend fun reverseEntry(
        fundId: String,
        isExpense: Boolean,
        transactionId: String,
        originalAmount: Long,
        reversalReason: String,
        adminEmail: String
    ): Result<WriteStatus> = withContext(ioDispatcher) {
        transactionRemoteDataSource.reverseEntry(
            fundId = fundId,
            isExpense = isExpense,
            transactionId = transactionId,
            originalAmount = originalAmount,
            reversalReason = reversalReason,
            adminEmail = adminEmail
        ).fold(
            onSuccess = { Result.success(it) },
            // The data source raises EntryAlreadyReversed and ResourceNotFound itself.
            onFailure = { error -> Result.failure(error.toDomainError()) }
        )
    }
}

/*
 * A stored entry becomes a domain model only through its DTO's validating toDomain(), and a list row
 * only from that model. A document that fails validation (an amount below 1, no date, an expense
 * description outside 3 to 250) is left out, so one bad document never breaks a screen, and logged
 * as one line with its collection, ID and reason. The reason is the mapper's own text, for logcat
 * only; it never reaches the user (Invariant 6).
 */
private const val TAG = "TransactionRepository"

private fun DepositDto.toValidDomain(): Deposit? = validOrNull(FirestoreSchema.DEPOSITS, depositId) { toDomain() }

private fun ExpenseDto.toValidDomain(): Expense? = validOrNull(FirestoreSchema.EXPENSES, expenseId) { toDomain() }

private inline fun <T> validOrNull(collection: String, documentId: String, toDomain: () -> T): T? =
    try {
        toDomain()
    } catch (e: IllegalArgumentException) {
        // For example: "Left out deposits/dep-1: Deposit amount must be a positive integer >= 1".
        Log.w(TAG, "Left out $collection/$documentId: ${e.message ?: e.javaClass.simpleName}")
        null
    }
