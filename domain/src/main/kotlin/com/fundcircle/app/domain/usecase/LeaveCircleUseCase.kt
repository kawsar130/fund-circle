package com.fundcircle.app.domain.usecase

import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.repository.MemberRepository
import javax.inject.Inject

/**
 * A member leaves a circle: membership ends, history stays.
 * The member document is marked LEFT and kept, with every deposit (Invariant 4), and the
 * member's email comes off the circle so it leaves Your circles and the five-circle limit.
 */
class LeaveCircleUseCase @Inject constructor(
    private val memberRepository: MemberRepository
) {

    suspend operator fun invoke(
        fundId: String,
        member: CircleMember,
        circle: FundCircle
    ): Result<Unit> {
        if (member.memberDocId.isBlank()) {
            return Result.failure(FundCircleError.Unexpected("leave-blank-member-id"))
        }
        // Same test as the rules: the admin is the adminId holder or the adminEmail holder,
        // whose member document may have a generated ID after a transfer.
        val isAdmin = circle.adminId == member.memberDocId ||
            (circle.adminEmail.isNotBlank() && circle.adminEmail.equals(member.email, ignoreCase = true))
        if (isAdmin) {
            return Result.failure(FundCircleError.Business.AdminMustHandOver)
        }

        return memberRepository.leaveCircle(
            fundId,
            member.memberDocId,
            member.email,
            MemberStatus.memberCountChange(member.status, MemberStatus.LEFT)
        )
    }
}
