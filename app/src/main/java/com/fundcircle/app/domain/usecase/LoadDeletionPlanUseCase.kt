package com.fundcircle.app.domain.usecase

import com.fundcircle.app.domain.model.CircleInDeletion
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.repository.FundRepository
import com.fundcircle.app.domain.repository.MemberRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** What deleting the account would do to each circle the person is in, right now. */
class LoadDeletionPlanUseCase @Inject constructor(
    private val fundRepository: FundRepository,
    private val memberRepository: MemberRepository,
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(): Result<List<CircleInDeletion>> = runCatchingCancellable {
        val session = authRepository.userSession.first() ?: throw FundCircleError.Authorization.SessionExpired
        val circles = fundRepository.observeUserCircles().first()
        val members = circles.associate { it.id to memberRepository.observeMembers(it.id).first() }
        DeletionPlanner.plan(circles, members, session.uid, session.email)
    }
}
