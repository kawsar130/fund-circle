package com.fundcircle.app.domain.model

/**
 * Lifecycle status of a member within a circle workspace.
 */
enum class MemberStatus {
    PENDING,
    ACTIVE,
    INACTIVE,
    LEFT;

    /**
     * Whether this member counts toward the circle's stored `memberCount`, which Your circles
     * shows as "2 members". Adding a member counts them; deactivating or leaving stops counting.
     */
    val countsAsMember: Boolean
        get() = this == ACTIVE || this == PENDING

    companion object {
        fun fromString(value: String): MemberStatus = entries.firstOrNull {
            it.name.equals(value.trim(), ignoreCase = true)
        } ?: PENDING

        /** How much `memberCount` moves when a member goes from [from] to [to]: -1, 0 or 1. */
        fun memberCountChange(from: MemberStatus, to: MemberStatus): Int =
            (if (to.countsAsMember) 1 else 0) - (if (from.countsAsMember) 1 else 0)
    }
}
