package com.fundcircle.app.domain.usecase

import com.fundcircle.app.domain.repository.AuthRepository
import javax.inject.Inject

/**
 * Stops the app reopening a circle at launch once the person is no longer in it: they left, or the
 * admin removed them. Without this the next launch opens a circle they can no longer read.
 */
class ForgetActiveCircleUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(fundId: String): Result<Unit> = authRepository.forgetActiveCircle(fundId)
}
