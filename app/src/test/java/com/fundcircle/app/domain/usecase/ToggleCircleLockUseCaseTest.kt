package com.fundcircle.app.domain.usecase

import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.repository.FundRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ToggleCircleLockUseCaseTest {

    private val fundRepository: FundRepository = mockk()
    private val useCase = ToggleCircleLockUseCase(fundRepository)

    @Test
    fun locks_throughTheRepository() = runTest {
        coEvery { fundRepository.toggleCircleLock("f1", true) } returns Result.success(Unit)

        assertThat(useCase("f1", lock = true).isSuccess).isTrue()
        coVerify(exactly = 1) { fundRepository.toggleCircleLock("f1", true) }
    }

    @Test
    fun aRefusalComesBackAsIs() = runTest {
        coEvery { fundRepository.toggleCircleLock("f1", false) } returns Result.failure(FundCircleError.Authorization.NotAuthorized)

        assertThat(useCase("f1", lock = false).exceptionOrNull()).isEqualTo(FundCircleError.Authorization.NotAuthorized)
    }

    @Test
    fun noCircle_writesNothing() = runTest {
        assertThat(useCase("", lock = true).exceptionOrNull()).isEqualTo(FundCircleError.NotFound.ResourceNotFound)
        coVerify(exactly = 0) { fundRepository.toggleCircleLock(any(), any()) }
    }
}
