package com.fundcircle.app.data.datasource.remote

import com.fundcircle.app.data.dto.CircleMemberDto
import com.fundcircle.app.data.dto.MemberKycDto
import kotlinx.coroutines.flow.Flow

/**
 * Remote data source contract for observing members and KYC from /funds/{fundId}/members subcollection.
 * Invariant 2: Atomic updates on member additions.
 * Invariant 3: Subcollection isolation under /funds/{fundId}/...
 */
interface MemberRemoteDataSource {
    fun observeMembers(fundId: String): Flow<List<CircleMemberDto>>
    fun observeMember(fundId: String, memberDocId: String): Flow<CircleMemberDto?>
    suspend fun getMemberKyc(fundId: String, memberDocId: String): Result<MemberKycDto>
    suspend fun updateMemberKyc(fundId: String, kyc: MemberKycDto): Result<Unit>
    /** Adds the member and their email to the circle, and raises their circle count, in one batch. */
    suspend fun inviteMember(fundId: String, member: CircleMemberDto): Result<Unit>
    /** Reactivates a left member's record and puts them back on the circle, in one batch. */
    suspend fun rejoinMember(
        fundId: String,
        memberDocId: String,
        email: String,
        name: String,
        phone: String,
        emailInCircle: Boolean
    ): Result<Unit>
    /** How many circles [email] belongs to (the five-circle limit); 0 when it has no count yet. */
    suspend fun getCircleCount(email: String): Result<Int>
    /**
     * Sets the member's status and moves the circle's memberCount by [memberCountChange], in one
     * batch. A [circleChange] of -1 takes [email] off memberEmails and lowers its circle count;
     * +1 puts it back and raises the count; 0 leaves both alone.
     */
    suspend fun toggleMemberStatus(
        fundId: String,
        memberDocId: String,
        email: String,
        status: String,
        memberCountChange: Int,
        circleChange: Int
    ): Result<Unit>
    /**
     * Marks the member LEFT, takes [email] off the circle's memberEmails and moves memberCount by
     * [memberCountChange], in one batch.
     */
    suspend fun leaveCircle(fundId: String, memberDocId: String, email: String, memberCountChange: Int): Result<Unit>
}
