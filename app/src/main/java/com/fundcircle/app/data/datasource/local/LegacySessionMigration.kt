package com.fundcircle.app.data.datasource.local

import android.content.SharedPreferences
import android.util.Log
import androidx.datastore.core.DataMigration
import com.fundcircle.app.core.security.SessionKeys
import kotlinx.coroutines.CancellationException

/**
 * MIGRATION ONLY (ADR 0006). Remove in a later release, with security-crypto and [LegacySessionFile],
 * once installs have moved to the new store.
 *
 * Moves a signed-in session out of the old EncryptedSharedPreferences file, so people stay signed in
 * and keep their remembered circle after the update. DataStore runs it before the first read:
 * [migrate] copies the fields, DataStore writes them to the new encrypted file, and only after that
 * write succeeds does [cleanUp] delete the old file and its master key.
 *
 * If the old file can't be opened (its Keystore key is broken, a known EncryptedSharedPreferences
 * failure), nothing is copied and the file is still removed: the person signs in again.
 */
class LegacySessionMigration(private val legacy: LegacySessionFile) : DataMigration<StoredSession> {

    override suspend fun shouldMigrate(currentData: StoredSession): Boolean = legacy.exists()

    override suspend fun migrate(currentData: StoredSession): StoredSession {
        // The new store already has a session (an earlier clean-up failed to remove the old file):
        // keep the newer one and just remove the old file.
        if (currentData != StoredSession.EMPTY) return currentData
        val prefs = try {
            legacy.open()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Old session file could not be opened; starting signed out", e)
            return currentData
        }
        return prefs.toStoredSession() ?: currentData
    }

    override suspend fun cleanUp() {
        legacy.erase()
    }

    private fun SharedPreferences.toStoredSession(): StoredSession? {
        val activeCircleId = getString(SessionKeys.KEY_ACTIVE_CIRCLE_ID, null)
        val uid = getString(SessionKeys.KEY_USER_UID, null)
        val email = getString(SessionKeys.KEY_USER_EMAIL, null)
        if ((uid == null || email == null) && activeCircleId == null) return null
        return StoredSession(
            uid = uid,
            email = email,
            displayName = getString(SessionKeys.KEY_DISPLAY_NAME, null).orEmpty(),
            photoUrl = getString(SessionKeys.KEY_PHOTO_URL, null),
            idToken = getString(SessionKeys.KEY_AUTH_TOKEN, null).orEmpty(),
            activeCircleId = activeCircleId,
        )
    }

    private companion object {
        const val TAG = "LegacySessionMigration"
    }
}
