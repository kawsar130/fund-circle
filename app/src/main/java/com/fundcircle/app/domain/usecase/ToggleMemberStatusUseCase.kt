package com.fundcircle.app.domain.usecase

import com.fundcircle.app.domain.model.CircleLimits
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.normalizedEmail
import com.fundcircle.app.domain.repository.FundRepository
import com.fundcircle.app.domain.repository.MemberRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Toggles a member's lifecycle status.
 * Invariant 4: Zero physical deletes. Marks member as ACTIVE, INACTIVE, or LEFT.
 *
 * A member marked LEFT comes off the circle's memberEmails, so they lose access and the circle
 * stops counting toward their five, the same as leaving on their own. Any other status puts them
 * back on it, within the five-circle limit.
 */
class ToggleMemberStatusUseCase @Inject constructor(
    private val memberRepository: MemberRepository,
    private val fundRepository: FundRepository
) {
    /** Moves the member from [from] to [to], and the circle's member count and email list with them. */
    suspend operator fun invoke(
        fundId: String,
        memberDocId: String,
        email: String,
        from: MemberStatus,
        to: MemberStatus
    ): Result<Unit> {
        val circleEmails = try {
            fundRepository.observeCircle(fundId).first().memberEmails
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val normalized = email.normalizedEmail()
        val emailInCircle = circleEmails.any { it.equals(normalized, ignoreCase = true) }

        val circleChange = when {
            to == MemberStatus.LEFT -> if (emailInCircle) -1 else 0
            else -> if (emailInCircle) 0 else 1
        }

        // Five-circle limit. If the count cannot be read (offline), the security rules still refuse
        // a sixth circle when the write reaches the server.
        if (circleChange > 0) {
            val circleCount = memberRepository.getCircleCount(normalized).getOrNull()
            if (circleCount != null && circleCount >= CircleLimits.MAX_CIRCLES) {
                return Result.failure(FundCircleError.Business.MemberCircleLimitReached)
            }
        }

        return memberRepository.toggleMemberStatus(
            fundId, memberDocId, normalized, to, MemberStatus.memberCountChange(from, to), circleChange
        )
    }
}
