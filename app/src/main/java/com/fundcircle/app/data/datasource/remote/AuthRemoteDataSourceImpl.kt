package com.fundcircle.app.data.datasource.remote

import com.fundcircle.app.core.auth.GoogleAuthClient
import com.fundcircle.app.core.common.Clock
import com.fundcircle.app.data.datasource.remote.FirestoreSchema.User
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.UserSession
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRemoteDataSourceImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val googleAuthClient: GoogleAuthClient,
    private val clock: Clock = Clock.SYSTEM
) : AuthRemoteDataSource {

    override val currentUserId: String?
        get() = firebaseAuth.currentUser?.uid

    override fun observeAuthState(): Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser?.uid)
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose {
            firebaseAuth.removeAuthStateListener(listener)
        }
    }

    override suspend fun signInWithGoogleCredential(idToken: String): UserSession {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        val authResult = firebaseAuth.signInWithCredential(credential).await()
        val user = authResult.user
            ?: throw FundCircleError.Authorization.AuthenticationFailed("Firebase user is null after sign in.")

        val firebaseAuthToken = try {
            user.getIdToken(false).await()?.token ?: idToken
        } catch (_: Exception) {
            idToken
        }

        val email = user.email ?: ""
        val displayName = user.displayName?.takeIf { it.isNotBlank() }
            ?: email.substringBefore("@").replaceFirstChar { it.uppercase() }
            .ifBlank { "Member" }

        val userSession = UserSession(
            uid = user.uid,
            email = email,
            displayName = displayName,
            photoUrl = user.photoUrl?.toString(),
            idToken = firebaseAuthToken,
            activeCircleId = null
        )

        // Sync to root /users/{userId} per API Specification § 3.8 and CUJ-01
        syncUserProfile(user.uid, email, displayName, user.photoUrl?.toString())

        return userSession
    }

    override suspend fun signOut() {
        googleAuthClient.clearCredentialState()
        firebaseAuth.signOut()
    }

    private suspend fun syncUserProfile(
        uid: String,
        email: String,
        displayName: String,
        photoUrl: String?
    ) {
        try {
            val userDocRef = firestore.collection(FirestoreSchema.USERS).document(uid)
            val snapshot = userDocRef.get().await()
            val now = clock.now()

            if (!snapshot.exists()) {
                val initialData = mapOf(
                    User.USER_ID to uid,
                    User.EMAIL to email,
                    User.DISPLAY_NAME to displayName,
                    User.PHOTO_URL to photoUrl,
                    User.CREATED_CIRCLE_COUNT to 0L,
                    User.CREATED_AT to now,
                    User.LAST_ACTIVE_AT to now
                )
                userDocRef.set(initialData).await()
            } else {
                val updateData = mapOf(
                    User.EMAIL to email,
                    User.DISPLAY_NAME to displayName,
                    User.PHOTO_URL to photoUrl,
                    User.LAST_ACTIVE_AT to now
                )
                userDocRef.set(updateData, SetOptions.merge()).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best effort sync: if get() threw (e.g. offline), queue an optimistic merge write into 100MB Firestore cache
            try {
                val now = clock.now()
                val fallbackData = mapOf(
                    User.USER_ID to uid,
                    User.EMAIL to email,
                    User.DISPLAY_NAME to displayName,
                    User.PHOTO_URL to photoUrl,
                    User.LAST_ACTIVE_AT to now
                )
                firestore.collection(FirestoreSchema.USERS).document(uid).set(fallbackData, SetOptions.merge())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Secondary best-effort guard
            }
        }
    }
}
