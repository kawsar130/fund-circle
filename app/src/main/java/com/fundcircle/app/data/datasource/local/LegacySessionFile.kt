package com.fundcircle.app.data.datasource.local

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.fundcircle.app.core.security.SessionKeys
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.KeyStore
import javax.inject.Inject
import javax.inject.Singleton

/**
 * MIGRATION ONLY (ADR 0006): the old EncryptedSharedPreferences session file, which
 * [LegacySessionMigration] reads once. Remove in a later release, with security-crypto.
 */
interface LegacySessionFile {
    /** True while the old file is still on the device. */
    fun exists(): Boolean

    /** Opens the old file. Throws if its key can't be used. */
    fun open(): SharedPreferences

    /** Removes the old file and its Keystore master key. Never throws. */
    fun erase()
}

@Singleton
class EncryptedLegacySessionFile @Inject constructor(
    @ApplicationContext private val context: Context,
) : LegacySessionFile {

    override fun exists(): Boolean =
        File(context.dataDir, "shared_prefs/${SessionKeys.PREFS_NAME}.xml").isFile

    override fun open(): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            context,
            SessionKeys.PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    override fun erase() {
        context.deleteSharedPreferences(SessionKeys.PREFS_NAME)
        // Only the old session file used this master key (nothing else in the app uses security-crypto).
        try {
            KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
                .deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
        } catch (e: Exception) {
            Log.w(TAG, "Old master key could not be removed", e)
        }
    }

    private companion object {
        const val TAG = "LegacySessionFile"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
    }
}
