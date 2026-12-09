package com.fundcircle.app.domain.model

/**
 * Domain entity representing a member/stakeholder in a circle.
 * Invariant 1: totalContributed is a 64-bit Long integer >= 0.
 * Both totals are read from the member document, never summed from the ledger (Invariant 2).
 */
data class CircleMember(
    /**
     * The member document's ID: the Firebase uid for the circle's creator, a random UUID for anyone
     * added later (kept after they sign in; people are matched by email). Stored as `userId`.
     */
    val memberDocId: String,
    /** The display code, such as "FC-001": not an ID to read or write by. Stored as `memberId`. */
    val memberCode: String,
    val email: String,
    val name: String,
    val phone: String = "",
    val role: MemberRole,
    val status: MemberStatus,
    val totalContributed: Long,
    /** Active (non-reversed) deposits recorded for this member. */
    val depositCount: Long = 0L,
    val joinedAt: Long,
    val lastActiveAt: Long
) {
    companion object {
        /** The display code of a circle's creator; later members count up from it. */
        const val FIRST_CODE = "FC-001"
    }
}
