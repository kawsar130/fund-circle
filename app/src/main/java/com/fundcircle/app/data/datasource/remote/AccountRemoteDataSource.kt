package com.fundcircle.app.data.datasource.remote

import com.fundcircle.app.data.dto.CircleMemberDto
import com.fundcircle.app.data.dto.FundCircleDto
import com.fundcircle.app.domain.repository.MemberRecordRef

/** Firestore and Firebase Auth calls for account deletion; each throws on failure. */
interface AccountRemoteDataSource {
    suspend fun reauthenticate(idToken: String)
    suspend fun loadMyCircles(email: String): List<FundCircleDto>
    suspend fun loadMembers(fundId: String): List<CircleMemberDto>
    suspend fun handOver(fundId: String, currentAdminDocId: String, newAdminDocId: String, newAdminEmail: String)
    suspend fun leaveCircle(fundId: String, memberDocId: String, email: String, memberCountChange: Int)
    suspend fun cancelInvite(fundId: String, memberDocId: String, email: String)
    suspend fun deleteOnlyYoursCircle(fundId: String, email: String)
    suspend fun eraseMyDetails(fundId: String, memberDocId: String)
    suspend fun leaveAsLastAdmin(fundId: String, memberDocId: String, email: String, memberCountChange: Int)
    suspend fun findMyMemberRecords(email: String): List<MemberRecordRef>
    suspend fun deleteProfile(uid: String)
    suspend fun deleteCircleCount(email: String)
    suspend fun deleteSignInAccount()
}
