package com.fundcircle.app.data.datasource.remote

import com.fundcircle.app.core.common.Clock
import com.fundcircle.app.data.dto.DepositDto
import com.fundcircle.app.core.common.WriteRejections
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.WriteKind
import com.fundcircle.app.data.dto.ExpenseDto
import com.fundcircle.app.domain.model.WriteStatus
import com.fundcircle.app.data.datasource.remote.FirestoreSchema.Entry
import com.fundcircle.app.data.datasource.remote.FirestoreSchema.Fund
import com.fundcircle.app.data.datasource.remote.FirestoreSchema.Member
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRemoteDataSourceImpl @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val networkMonitor: NetworkMonitor,
    private val writeRejections: WriteRejections,
    private val clock: Clock = Clock.SYSTEM
) : TransactionRemoteDataSource {

    private fun entries(fundId: String, collection: String): Query =
        firestore.collection(FirestoreSchema.FUNDS).document(fundId).collection(collection)

    // Every entry listener includes metadata changes, so "Waiting to sync" clears when the server confirms.
    override fun observeRecentDeposits(fundId: String, limit: Int): Flow<List<DepositDto>> =
        entries(fundId, FirestoreSchema.DEPOSITS)
            .orderBy(Entry.DEPOSIT_DATE, Query.Direction.DESCENDING)
            .limit(limit.toLong())
            .observeList(MetadataChanges.INCLUDE) { it.toDepositDto(fundId) }

    override fun observeRecentExpenses(fundId: String, limit: Int): Flow<List<ExpenseDto>> =
        entries(fundId, FirestoreSchema.EXPENSES)
            .orderBy(Entry.EXPENSE_DATE, Query.Direction.DESCENDING)
            .limit(limit.toLong())
            .observeList(MetadataChanges.INCLUDE) { it.toExpenseDto(fundId) }

    override fun observeDepositsChangedSince(
        fundId: String,
        field: String,
        since: Long,
        limit: Int
    ): Flow<List<DepositDto>> =
        entries(fundId, FirestoreSchema.DEPOSITS)
            .whereGreaterThan(field, since)
            .orderBy(field, Query.Direction.DESCENDING)
            .limit(limit.toLong())
            .observeList(MetadataChanges.INCLUDE) { it.toDepositDto(fundId) }

    override fun observeExpensesChangedSince(
        fundId: String,
        field: String,
        since: Long,
        limit: Int
    ): Flow<List<ExpenseDto>> =
        entries(fundId, FirestoreSchema.EXPENSES)
            .whereGreaterThan(field, since)
            .orderBy(field, Query.Direction.DESCENDING)
            .limit(limit.toLong())
            .observeList(MetadataChanges.INCLUDE) { it.toExpenseDto(fundId) }

    override fun observeDeposits(fundId: String): Flow<List<DepositDto>> =
        entries(fundId, FirestoreSchema.DEPOSITS)
            .orderBy(Entry.DEPOSIT_DATE, Query.Direction.DESCENDING)
            .observeList(MetadataChanges.INCLUDE) { it.toDepositDto(fundId) }

    override fun observeExpenses(fundId: String): Flow<List<ExpenseDto>> =
        entries(fundId, FirestoreSchema.EXPENSES)
            .orderBy(Entry.EXPENSE_DATE, Query.Direction.DESCENDING)
            .observeList(MetadataChanges.INCLUDE) { it.toExpenseDto(fundId) }

    override fun observeDeposit(fundId: String, depositId: String): Flow<DepositDto?> =
        firestore.collection(FirestoreSchema.FUNDS).document(fundId)
            .collection(FirestoreSchema.DEPOSITS).document(depositId)
            .observeDocument(MetadataChanges.INCLUDE) { snapshot ->
                if (snapshot != null && snapshot.exists()) snapshot.toDepositDto(fundId) else null
            }

    override fun observeExpense(fundId: String, expenseId: String): Flow<ExpenseDto?> =
        firestore.collection(FirestoreSchema.FUNDS).document(fundId)
            .collection(FirestoreSchema.EXPENSES).document(expenseId)
            .observeDocument(MetadataChanges.INCLUDE) { snapshot ->
                if (snapshot != null && snapshot.exists()) snapshot.toExpenseDto(fundId) else null
            }

    /** The stored ID and circle win; older documents without them take the path's. */
    private fun DocumentSnapshot.toDepositDto(fundId: String): DepositDto? =
        toObject(DepositDto::class.java)?.let { dto ->
            dto.copy(
                depositId = dto.depositId.ifBlank { id },
                fundId = dto.fundId.ifBlank { fundId },
                isPendingSync = metadata.hasPendingWrites()
            )
        }

    private fun DocumentSnapshot.toExpenseDto(fundId: String): ExpenseDto? =
        toObject(ExpenseDto::class.java)?.let { dto ->
            dto.copy(
                expenseId = dto.expenseId.ifBlank { id },
                fundId = dto.fundId.ifBlank { fundId },
                isPendingSync = metadata.hasPendingWrites()
            )
        }

    override suspend fun recordDeposit(fundId: String, deposit: DepositDto): Result<WriteStatus> = try {
        val batch = firestore.batch()
        val fundRef = firestore.collection(FirestoreSchema.FUNDS).document(fundId)
        val depositRef = fundRef.collection(FirestoreSchema.DEPOSITS).document(deposit.depositId)
        val memberRef = fundRef.collection(FirestoreSchema.MEMBERS).document(deposit.memberId)
        val now = clock.now()

        batch.set(depositRef, deposit.copy(createdAt = now))
        batch.update(
            fundRef,
            mapOf(
                Fund.TOTAL_DEPOSITS to FieldValue.increment(deposit.amount),
                Fund.RECORDED_BALANCE to FieldValue.increment(deposit.amount),
                Fund.UPDATED_AT to now,
                Fund.LAST_TX_ID to deposit.depositId
            )
        )
        // Per-member aggregates, so the roster and reports never scan the ledger (Invariant 2)
        batch.update(
            memberRef,
            mapOf(
                Member.TOTAL_CONTRIBUTED to FieldValue.increment(deposit.amount),
                Member.DEPOSIT_COUNT to FieldValue.increment(1L)
            )
        )

        Result.success(batch.commit().awaitSyncOrQueue(networkMonitor, writeRejections, WriteKind.DEPOSIT))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    override suspend fun recordExpense(fundId: String, expense: ExpenseDto): Result<WriteStatus> = try {
        val batch = firestore.batch()
        val fundRef = firestore.collection(FirestoreSchema.FUNDS).document(fundId)
        val expenseRef = fundRef.collection(FirestoreSchema.EXPENSES).document(expense.expenseId)
        val now = clock.now()

        batch.set(expenseRef, expense.copy(createdAt = now))
        batch.update(
            fundRef,
            mapOf(
                Fund.TOTAL_EXPENSES to FieldValue.increment(expense.amount),
                Fund.RECORDED_BALANCE to FieldValue.increment(-expense.amount),
                Fund.UPDATED_AT to now,
                Fund.LAST_TX_ID to expense.expenseId
            )
        )

        Result.success(batch.commit().awaitSyncOrQueue(networkMonitor, writeRejections, WriteKind.EXPENSE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }

    /**
     * Reverses a deposit or expense as one atomic batch. A batch (unlike a
     * transaction) also works offline; firestore.rules reject a second
     * reversal of the same document, so concurrent admins can't reverse it twice.
     */
    override suspend fun reverseEntry(
        fundId: String,
        isExpense: Boolean,
        transactionId: String,
        originalAmount: Long,
        reversalReason: String,
        adminEmail: String
    ): Result<WriteStatus> = try {
        val fundRef = firestore.collection(FirestoreSchema.FUNDS).document(fundId)
        val subCollectionName = if (isExpense) FirestoreSchema.EXPENSES else FirestoreSchema.DEPOSITS
        val txRef = fundRef.collection(subCollectionName).document(transactionId)

        val source = if (networkMonitor.isOnlineNow()) Source.DEFAULT else Source.CACHE
        val txSnapshot = txRef.get(source).await()
        // Domain errors are raised here, where the cause is known, so the repository never has to
        // guess from an exception type (an SDK IllegalStateException is not "already reversed").
        if (!txSnapshot.exists()) {
            throw FundCircleError.NotFound.ResourceNotFound
        }

        val alreadyReversed = txSnapshot.getBoolean(Entry.IS_VOID) ?: false
        if (alreadyReversed) {
            throw FundCircleError.Conflict.EntryAlreadyReversed(transactionId)
        }

        val docAmount = txSnapshot.getLong(Entry.AMOUNT)
        val effectiveAmount = if (docAmount != null && docAmount > 0L) docAmount else originalAmount

        val now = clock.now()
        val batch = firestore.batch()
        batch.update(
            txRef,
            mapOf<String, Any>(
                Entry.IS_VOID to true,
                Entry.VOID_REASON to reversalReason,
                Entry.VOIDED_BY to adminEmail,
                Entry.VOIDED_AT to now
            )
        )

        val parentUpdates = if (isExpense) {
            mapOf<String, Any>(
                Fund.TOTAL_EXPENSES to FieldValue.increment(-effectiveAmount),
                Fund.RECORDED_BALANCE to FieldValue.increment(effectiveAmount),
                Fund.UPDATED_AT to now,
                Fund.LAST_TX_ID to transactionId
            )
        } else {
            mapOf<String, Any>(
                Fund.TOTAL_DEPOSITS to FieldValue.increment(-effectiveAmount),
                Fund.RECORDED_BALANCE to FieldValue.increment(-effectiveAmount),
                Fund.UPDATED_AT to now,
                Fund.LAST_TX_ID to transactionId
            )
        }
        batch.update(fundRef, parentUpdates)

        if (!isExpense) {
            // On a deposit, the memberId field holds the contributor's member document ID.
            val memberDocId = txSnapshot.getString(Entry.MEMBER_ID).orEmpty()
            if (memberDocId.isNotBlank()) {
                batch.update(
                    fundRef.collection(FirestoreSchema.MEMBERS).document(memberDocId),
                    mapOf<String, Any>(
                        Member.TOTAL_CONTRIBUTED to FieldValue.increment(-effectiveAmount),
                        Member.DEPOSIT_COUNT to FieldValue.increment(-1L)
                    )
                )
            }
        }

        Result.success(batch.commit().awaitSyncOrQueue(networkMonitor, writeRejections, WriteKind.REVERSAL))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        Result.failure(e)
    }
}
