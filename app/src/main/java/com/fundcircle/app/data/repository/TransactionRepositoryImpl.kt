package com.fundcircle.app.data.repository

import com.fundcircle.app.core.common.IoDispatcher
import com.fundcircle.app.data.datasource.remote.TransactionRemoteDataSource
import com.fundcircle.app.data.datasource.remote.FirestoreSchema
import com.fundcircle.app.data.dto.toDomain
import com.fundcircle.app.data.dto.toDto
import com.fundcircle.app.data.dto.toTransactionItem
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.Expense
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.TransactionItem
import com.fundcircle.app.domain.model.WriteStatus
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
            val depositItems = deposits.mapNotNull { runCatching { it.toTransactionItem() }.getOrNull() }
            val expenseItems = expenses.mapNotNull { runCatching { it.toTransactionItem() }.getOrNull() }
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
            val deposits = (depositsCreated + depositsReversed).mapNotNull { runCatching { it.toTransactionItem() }.getOrNull() }
            val expenses = (expensesCreated + expensesReversed).mapNotNull { runCatching { it.toTransactionItem() }.getOrNull() }
            (deposits + expenses)
                .distinctBy { it.isExpense to it.id }
                .sortedWith(compareByDescending<TransactionItem> { maxOf(it.createdAt, it.reversedAt ?: 0L) }.thenByDescending { it.id })
                .take(limit)
        }.catch { e ->
            throw e.toDomainError()
        }.flowOn(ioDispatcher)

    override fun observeDeposits(fundId: String): Flow<List<Deposit>> =
        transactionRemoteDataSource.observeDeposits(fundId)
            .map { dtos -> dtos.mapNotNull { runCatching { it.toDomain() }.getOrNull() } }
            .catch { e -> throw e.toDomainError() }
            .flowOn(ioDispatcher)

    override fun observeExpenses(fundId: String): Flow<List<Expense>> =
        transactionRemoteDataSource.observeExpenses(fundId)
            .map { dtos -> dtos.mapNotNull { runCatching { it.toDomain() }.getOrNull() } }
            .catch { e -> throw e.toDomainError() }
            .flowOn(ioDispatcher)

    override fun observeDeposit(fundId: String, depositId: String): Flow<Deposit?> =
        transactionRemoteDataSource.observeDeposit(fundId, depositId)
            .map { dto -> dto?.runCatching { toDomain() }?.getOrNull() }
            .catch { e -> throw e.toDomainError() }
            .flowOn(ioDispatcher)

    override fun observeExpense(fundId: String, expenseId: String): Flow<Expense?> =
        transactionRemoteDataSource.observeExpense(fundId, expenseId)
            .map { dto -> dto?.runCatching { toDomain() }?.getOrNull() }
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
