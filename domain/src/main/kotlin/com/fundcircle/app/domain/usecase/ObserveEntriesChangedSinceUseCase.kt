package com.fundcircle.app.domain.usecase

import com.fundcircle.app.domain.model.TransactionItem
import com.fundcircle.app.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Observes entries saved or reversed after a time, for Home's "new since your last visit".
 * A display list only: totals still come from the circle document (Invariant 2).
 */
class ObserveEntriesChangedSinceUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository
) {
    operator fun invoke(fundId: String, since: Long, limit: Int): Flow<List<TransactionItem>> =
        transactionRepository.observeEntriesChangedSince(fundId, since, limit)
}
