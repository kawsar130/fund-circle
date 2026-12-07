package com.fundcircle.app.domain.usecase

import com.fundcircle.app.domain.model.CircleInDeletion
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.DeletionCase
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.MemberStatus
import java.util.Locale

/**
 * Sorts the circles a person is in by what deleting their account does to each (account deletion
 * design, "Circle cases"). Pure: it reads only what it is given, so it can be tested on its own.
 */
object DeletionPlanner {

    fun plan(
        circles: List<FundCircle>,
        members: Map<String, List<CircleMember>>,
        uid: String,
        email: String
    ): List<CircleInDeletion> {
        val me = email.trim().lowercase(Locale.ROOT)
        fun isMe(member: CircleMember) =
            (uid.isNotBlank() && member.memberDocId == uid) || member.email.trim().lowercase(Locale.ROOT) == me

        return circles.map { circle ->
            val roster = members[circle.id].orEmpty()
            val self = roster.firstOrNull { it.memberDocId == uid } ?: roster.firstOrNull(::isMe)
            val others = roster.filterNot(::isMe)
            // Same test as the rules: the admin is the adminId holder or the adminEmail holder.
            val isAdmin = (uid.isNotBlank() && circle.adminId == uid) ||
                (circle.adminEmail.isNotBlank() && circle.adminEmail.trim().lowercase(Locale.ROOT) == me)
            val onlyMe = circle.memberEmails.map { it.trim().lowercase(Locale.ROOT) }.distinct() == listOf(me)
            val candidates = others.filter { it.status == MemberStatus.ACTIVE }

            when {
                !isAdmin -> CircleInDeletion(circle, DeletionCase.LEAVE, self)
                onlyMe && !circle.hadOtherMembers -> CircleInDeletion(circle, DeletionCase.ONLY_YOURS, self)
                candidates.isNotEmpty() -> CircleInDeletion(circle, DeletionCase.HAND_OVER, self, candidates = candidates)
                else -> CircleInDeletion(
                    circle, DeletionCase.LAST_ONE, self,
                    pendingInvites = others.filter { it.status == MemberStatus.PENDING }
                )
            }
        }
    }
}
