package com.fundcircle.app.data.datasource.local

import com.fundcircle.app.domain.model.UserSession
import kotlinx.serialization.Serializable

/**
 * What the session store keeps on the device, as JSON before encryption. It holds the same fields the
 * old EncryptedSharedPreferences file did, and like that file it can hold an active circle with no one
 * signed in. Fields only ever get added, with defaults, so an older file still reads.
 */
@Serializable
data class StoredSession(
    val uid: String? = null,
    val email: String? = null,
    val displayName: String = "",
    val photoUrl: String? = null,
    val idToken: String = "",
    val activeCircleId: String? = null,
) {
    /** The signed-in session, or null when the uid or email is missing (the old store's rule). */
    fun toUserSession(): UserSession? {
        if (uid == null || email == null) return null
        return UserSession(
            uid = uid,
            email = email,
            displayName = displayName,
            photoUrl = photoUrl,
            idToken = idToken,
            activeCircleId = activeCircleId,
        )
    }

    companion object {
        val EMPTY = StoredSession()

        fun from(session: UserSession) = StoredSession(
            uid = session.uid,
            email = session.email,
            displayName = session.displayName,
            photoUrl = session.photoUrl,
            idToken = session.idToken,
            activeCircleId = session.activeCircleId,
        )
    }
}
