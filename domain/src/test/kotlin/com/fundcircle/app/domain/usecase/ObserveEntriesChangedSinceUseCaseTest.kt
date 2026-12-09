package com.fundcircle.app.domain.usecase

import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.domain.repository.TransactionRepository
import com.fundcircle.app.testutil.aTransactionItem
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ObserveEntriesChangedSinceUseCaseTest {

    @Test
    fun delegatesToRepository() = runTest {
        val item = aTransactionItem(
            id = "d1", fundId = "f1", isExpense = false, title = "M", amount = 1L, timestamp = 1L,
            paymentMethod = PaymentMethod.CASH, isReversed = false, createdAt = 2_000L
        )
        val repository: TransactionRepository = mockk()
        every { repository.observeEntriesChangedSince("f1", 1_000L, 11) } returns flowOf(listOf(item))

        val result = ObserveEntriesChangedSinceUseCase(repository)("f1", since = 1_000L, limit = 11).first()

        assertThat(result).containsExactly(item)
    }
}
