package com.fundcircle.app.domain.repository

import com.fundcircle.app.domain.model.UserSession
import kotlinx.coroutines.flow.Flow

/**
 * Pure Kotlin repository interface for authentication and session management
 * as specified in API Specification § 6 (this file is the contract).
 */
interface AuthRepository {
    /** Emits real-time authentication session state */
    val userSession: Flow<UserSession?>

    /** Authenticates using Google ID Token from Credential Manager */
    suspend fun signInWithGoogle(idToken: String): Result<UserSession>

    /** Clears session state and signs out from Firebase */
    suspend fun signOut(): Result<Unit>

    /** Retrieves the active circle ID kept in the encrypted session store on the device */
    suspend fun getActiveCircleId(): String?

    /** Persists the last viewed circle ID for fast-path launch */
    suspend fun setActiveCircleId(fundId: String): Result<Unit>

    /**
     * Stops reopening [fundId] at launch, once the person is no longer in it. Leaves the remembered
     * circle alone if it is another one.
     */
    suspend fun forgetActiveCircle(fundId: String): Result<Unit>
}
