package com.fundcircle.app.domain.repository

import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.FundCircle

/** Where a person's member record sits: in which circle, under which document id. */
data class MemberRecordRef(val fundId: String, val memberDocId: String)

/**
 * The writes account deletion needs beyond leaving and handing over (account deletion design,
 * "Order of work"). Every one waits for the server, so a step that returns success really happened.
 */
interface AccountRepository {
    /** Signs in again with a fresh Google ID token; Firebase deletes accounts only after a recent sign-in. */
    suspend fun reauthenticate(idToken: String): Result<Unit>

    /** The circles the person is in, read from the server (never the cache), to decide each one's case. */
    suspend fun loadMyCircles(email: String): Result<List<FundCircle>>

    /** A circle's members, read from the server. */
    suspend fun loadMembers(fundId: String): Result<List<CircleMember>>

    /** Makes [newAdminDocId] the admin, as Transfer admin role does, waiting for the server. */
    suspend fun handOver(fundId: String, currentAdminDocId: String, newAdminDocId: String, newAdminEmail: String): Result<Unit>

    /** Leaves the circle as a member, as Leave circle does, waiting for the server. */
    suspend fun leaveCircle(fundId: String, memberDocId: String, email: String, memberCountChange: Int): Result<Unit>

    /** Cancels an invite that was never taken up: the record goes Left and the email comes off. */
    suspend fun cancelInvite(fundId: String, memberDocId: String, email: String): Result<Unit>

    /** Deletes a circle that only ever had the person, entries first, then the circle with their count. */
    suspend fun deleteOnlyYoursCircle(fundId: String, email: String): Result<Unit>

    /** Blanks the name and phone on the record, and the National ID and nominee if any. */
    suspend fun eraseMyDetails(record: MemberRecordRef): Result<Unit>

    /** Leaves a shared circle as its last admin: locked, admin cleared, counts lowered. */
    suspend fun leaveAsLastAdmin(fundId: String, memberDocId: String, email: String, memberCountChange: Int): Result<Unit>

    /** Every member record with the person's email, in any circle, including ones they left. */
    suspend fun findMyMemberRecords(email: String): Result<List<MemberRecordRef>>

    /** Deletes /users/{uid} and its invitations. */
    suspend fun deleteProfile(uid: String): Result<Unit>

    /** Deletes the person's circle count, which is zero by now; does nothing if it is already gone. */
    suspend fun deleteCircleCount(email: String): Result<Unit>

    /** Deletes the Firebase sign-in account; success if it is already gone. */
    suspend fun deleteSignInAccount(): Result<Unit>
}
