package com.fundcircle.app.domain.usecase

import com.fundcircle.app.domain.model.CircleInDeletion
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.repository.AccountRepository
import com.fundcircle.app.domain.repository.AuthRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * What deleting the account would do to each circle the person is in, read from the server: the
 * case decides who is removed and whether a circle is locked, so a cached roster mustn't decide it.
 */
class LoadDeletionPlanUseCase @Inject constructor(
    private val accountRepository: AccountRepository,
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(): Result<List<CircleInDeletion>> = runCatchingCancellable {
        val session = authRepository.userSession.first() ?: throw FundCircleError.Authorization.SessionExpired
        val circles = accountRepository.loadMyCircles(session.email).getOrThrow()
        val members = circles.associate { it.id to accountRepository.loadMembers(it.id).getOrThrow() }
        DeletionPlanner.plan(circles, members, session.uid, session.email)
    }
}
