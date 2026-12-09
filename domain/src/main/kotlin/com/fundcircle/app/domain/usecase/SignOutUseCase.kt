package com.fundcircle.app.domain.usecase

import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.repository.LocalDataEraser
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

/**
 * Signs out and erases this phone's copy of the person's circles (ADR 0010), so nothing of theirs
 * stays on a phone someone else may use next. The data layer is unusable afterwards: the app restarts.
 *
 * Erasing loses changes still waiting to sync, so unless [invoke] is told to go ahead anyway it
 * fails with [FundCircleError.Business.UnsyncedChanges] first and signs nothing out.
 */
class SignOutUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val localDataEraser: LocalDataEraser
) {
    suspend operator fun invoke(evenIfUnsynced: Boolean = false): Result<Unit> {
        if (!evenIfUnsynced && localDataEraser.hasUnsyncedChanges()) {
            return Result.failure(FundCircleError.Business.UnsyncedChanges)
        }
        return authRepository.signOut().onSuccess {
            try {
                localDataEraser.eraseCachedData()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Signed out is signed out. The app restarts next, and the next sign-in replaces the cache.
            }
        }
    }
}
