package com.fundcircle.app.presentation.screens.dashboard

import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.presentation.common.extractInitials

/** The faces and count on Home's members line. */
data class MembersLineContent(val initials: List<String>, val count: Int)

object MembersLine {

    private const val MAX_FACES = 4

    /**
     * Active and invited members, the ones the circle's member count holds, so Home says the same
     * number as Your circles. The faces are the first four by join date, leaving out the signed-in
     * member whenever anyone else is in the circle.
     */
    fun build(members: List<CircleMember>, selfEmail: String?): MembersLineContent {
        val active = members.filter { it.status.countsAsMember }.sortedBy { it.joinedAt }
        val others = active.filterNot { selfEmail != null && it.email.equals(selfEmail, ignoreCase = true) }
        val faces = (others.ifEmpty { active }).take(MAX_FACES).map { extractInitials(it.name) }
        return MembersLineContent(initials = faces, count = active.size)
    }
}
