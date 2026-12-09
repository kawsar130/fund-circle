package com.fundcircle.app.domain.usecase

import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.repository.FundRepository
import javax.inject.Inject

/**
 * Locks or unlocks a circle (admin only; the security rules enforce that). While a circle is
 * locked, new entries and reversals are refused (CircleLockGuard, and the rules).
 */
class ToggleCircleLockUseCase @Inject constructor(
    private val fundRepository: FundRepository
) {
    suspend operator fun invoke(fundId: String, lock: Boolean): Result<Unit> {
        if (fundId.isBlank()) return Result.failure(FundCircleError.NotFound.ResourceNotFound)
        return fundRepository.toggleCircleLock(fundId, lock)
    }
}
