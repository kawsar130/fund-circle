package com.fundcircle.app.presentation.screens.members

import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.MemberNames
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.presentation.common.extractInitials

/** The second line of a member's row (spec 6.8). */
sealed interface MemberLine {
    /** "৳25,000 paid in, 3 deposits", from the member's stored totals (Invariant 2). */
    data class Totals(val amount: Long, val deposits: Long) : MemberLine
    /** "No deposits yet" */
    data object NoDeposits : MemberLine
    /** "Invited": added by the admin, not joined yet. */
    data object Invited : MemberLine
}

data class MemberRowContent(
    val memberDocId: String,
    val name: UiText,
    val initials: String,
    val line: MemberLine,
    val isSelf: Boolean,
    val isAdmin: Boolean
)

/** Members in the first panel, and those who have left or been deactivated in the second. */
data class MembersContent(
    val active: List<MemberRowContent> = emptyList(),
    val noLongerActive: List<MemberRowContent> = emptyList()
)

object MembersList {

    fun build(
        members: List<CircleMember>,
        selfUid: String?,
        selfEmail: String?,
        adminId: String,
        query: String
    ): MembersContent {
        val needle = query.trim()
        val rows = members
            .filter { needle.isEmpty() || it.matches(needle) }
            .map { it.toRow(selfUid, selfEmail, adminId) to it.status }
        return MembersContent(
            active = rows.filter { (_, status) -> status == MemberStatus.ACTIVE || status == MemberStatus.PENDING }.map { it.first },
            noLongerActive = rows.filter { (_, status) -> status == MemberStatus.INACTIVE || status == MemberStatus.LEFT }.map { it.first }
        )
    }

    private fun CircleMember.matches(needle: String): Boolean =
        listOf(name, phone, email, memberCode).any { it.contains(needle, ignoreCase = true) }

    private fun CircleMember.toRow(selfUid: String?, selfEmail: String?, adminId: String): MemberRowContent {
        val isSelf = (selfUid != null && memberDocId == selfUid) ||
            (selfEmail != null && email.equals(selfEmail, ignoreCase = true))
        val shownName = MemberNames.display(name).ifBlank { email }
        return MemberRowContent(
            memberDocId = memberDocId,
            name = if (isSelf) UiText.StringResource(R.string.entry_row_you) else UiText.DynamicString(shownName),
            initials = extractInitials(shownName),
            line = when {
                status == MemberStatus.PENDING -> MemberLine.Invited
                totalContributed <= 0L -> MemberLine.NoDeposits
                else -> MemberLine.Totals(totalContributed, depositCount)
            },
            isSelf = isSelf,
            isAdmin = role == MemberRole.ADMIN || memberDocId == adminId
        )
    }
}
