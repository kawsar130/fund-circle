package com.fundcircle.app.domain.repository

import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.MemberKyc
import com.fundcircle.app.domain.model.MemberStatus
import kotlinx.coroutines.flow.Flow

/**
 * Pure Kotlin repository contract for observing and managing circle members and KYC details.
 * Conforms to API Specification § 6 (this file is the contract).
 */
interface MemberRepository {
    /**
     * Observes the list of members in a circle.
     */
    fun observeMembers(fundId: String): Flow<List<CircleMember>>

    /**
     * Observes a single member by their member document ID.
     */
    fun observeMember(fundId: String, memberDocId: String): Flow<CircleMember?>

    /**
     * Retrieves strictly admin-scoped and self-scoped KYC identity PII.
     */
    suspend fun getMemberKyc(fundId: String, memberDocId: String): Result<MemberKyc>

    /**
     * Updates KYC identity details for a member.
     */
    suspend fun updateMemberKyc(fundId: String, kyc: MemberKyc): Result<Unit>

    /**
     * Adds back someone who left, on their own member record ([memberDocId]), so they keep their
     * member number and history: the record turns ACTIVE with the [name] and [phone] given, the
     * circle's member count rises by one and, unless [emailInCircle], their email goes back on the
     * circle and their circle count rises by one, all in one write.
     */
    suspend fun rejoinMember(
        fundId: String,
        memberDocId: String,
        email: String,
        name: String,
        phone: String,
        emailInCircle: Boolean
    ): Result<Unit>

    /** How many circles [email] belongs to, for the five-circle limit. */
    suspend fun getCircleCount(email: String): Result<Int>

    /**
     * Adds a member by Gmail address in one atomic write, ACTIVE straight away. No invitation is
     * sent; the circle appears in their Your circles when they sign in with that Google account.
     */
    suspend fun inviteMember(
        fundId: String,
        name: String,
        phone: String,
        email: String,
        memberCode: String
    ): Result<Unit>

    /**
     * Updates a member's lifecycle status (e.g. ACTIVE, INACTIVE, LEFT) and moves the circle's
     * stored member count by [memberCountChange] in the same write. A [circleChange] of -1 takes
     * [email] off the circle (no access, no longer counted toward their five); +1 puts it back.
     * Invariant 4: Zero physical deletes.
     */
    suspend fun toggleMemberStatus(
        fundId: String,
        memberDocId: String,
        email: String,
        status: MemberStatus,
        memberCountChange: Int,
        circleChange: Int
    ): Result<Unit>
    /**
     * The signed-in member leaves: their member document (keyed by [memberDocId], which for an
     * invited member is a generated ID, not their Auth UID) is marked LEFT and kept, and [email]
     * comes off the circle's memberEmails in the same write, so the circle leaves Your circles
     * and stops counting toward the five-circle limit. The circle's member count moves by
     * [memberCountChange] in the same write. Nothing is deleted.
     */
    suspend fun leaveCircle(fundId: String, memberDocId: String, email: String, memberCountChange: Int): Result<Unit>
}
