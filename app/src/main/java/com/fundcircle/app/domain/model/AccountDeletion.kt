package com.fundcircle.app.domain.model

/** What deleting an account does to one circle the person is in. */
enum class DeletionCase {
    /** Only ever had them: deleted, with its entries. */
    ONLY_YOURS,

    /** They manage it and someone else is active: that member becomes admin, then they leave. */
    HAND_OVER,

    /** They manage it and no one else is active: invites are cancelled, it is locked, they leave last. */
    LAST_ONE,

    /** Someone else manages it: they leave. */
    LEAVE
}

data class CircleInDeletion(
    val circle: FundCircle,
    val case: DeletionCase,
    /** The person's own member record in this circle. */
    val self: CircleMember?,
    /** Active members other than the person, who can take over (HAND_OVER only). */
    val candidates: List<CircleMember> = emptyList(),
    /** Invited members who never joined, whose invites are cancelled (LAST_ONE only). */
    val pendingInvites: List<CircleMember> = emptyList()
)
