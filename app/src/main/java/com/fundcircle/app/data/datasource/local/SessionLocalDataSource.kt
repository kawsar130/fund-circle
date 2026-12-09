package com.fundcircle.app.data.datasource.local

import com.fundcircle.app.domain.model.UserSession
import kotlinx.coroutines.flow.Flow

/**
 * Local data source contract for managing encrypted user session and circle preferences.
 */
interface SessionLocalDataSource {
    fun getUserSession(): UserSession?
    fun observeUserSession(): Flow<UserSession?>
    fun saveUserSession(session: UserSession)

    /** Clears the session and returns only once that is written to disk. */
    suspend fun clearSession()
    fun getActiveCircleId(): String?
    fun setActiveCircleId(fundId: String)

    /** Clears the remembered circle if it is [fundId]; any other circle stays remembered. */
    fun forgetActiveCircleId(fundId: String)
}
