package com.fundcircle.app.data.datasource.remote

import com.fundcircle.app.domain.repository.MemberRecordRef

/** Firestore and Firebase Auth calls for account deletion; each throws on failure. */
interface AccountRemoteDataSource {
    suspend fun reauthenticate(idToken: String)
    suspend fun deleteOnlyYoursCircle(fundId: String, email: String)
    suspend fun eraseMyDetails(fundId: String, memberDocId: String)
    suspend fun leaveAsLastAdmin(fundId: String, memberDocId: String, email: String, memberCountChange: Int)
    suspend fun findMyMemberRecords(email: String): List<MemberRecordRef>
    suspend fun deleteProfile(uid: String)
    suspend fun deleteCircleCount(email: String)
    suspend fun deleteSignInAccount()
}
