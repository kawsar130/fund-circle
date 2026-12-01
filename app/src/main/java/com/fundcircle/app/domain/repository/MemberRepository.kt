package com.fundcircle.app.domain.repository

import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.MemberKyc
import com.fundcircle.app.domain.model.MemberStatus
import kotlinx.coroutines.flow.Flow

/**
 * Pure Kotlin repository contract for observing and managing circle members and KYC details.
 * Conforms to API Specification § 5.4.
 */
interface MemberRepository {
    /**
     * Observes the list of members in a circle.
     */
    fun observeMembers(fundId: String): Flow<List<CircleMember>>

    /**
     * Observes a single member profile by userId.
     */
    fun observeMember(fundId: String, userId: String): Flow<CircleMember?>

    /**
     * Retrieves strictly admin-scoped and self-scoped KYC identity PII.
     */
    suspend fun getMemberKyc(fundId: String, userId: String): Result<MemberKyc>

    /**
     * Updates KYC identity details for a member.
     */
    suspend fun updateMemberKyc(fundId: String, kyc: MemberKyc): Result<Unit>

    /** How many circles [email] belongs to, for the five-circle limit. */
    suspend fun getCircleCount(email: String): Result<Int>

    /**
     * Dispatches an atomic circle membership addition and in-app invitation.
     */
    suspend fun inviteMember(
        fundId: String,
        name: String,
        phone: String,
        email: String,
        memberId: String
    ): Result<Unit>

    /**
     * Updates a member's lifecycle status (e.g. ACTIVE, INACTIVE, LEFT) and moves the circle's
     * stored member count by [memberCountChange] in the same write.
     * Invariant 4: Zero physical deletes.
     */
    suspend fun toggleMemberStatus(
        fundId: String,
        userId: String,
        status: MemberStatus,
        memberCountChange: Int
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
