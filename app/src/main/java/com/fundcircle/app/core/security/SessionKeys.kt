package com.fundcircle.app.core.security

/**
 * Where the signed-in session is kept on the device (API Specification § 2, ADR 0006).
 */
object SessionKeys {
    /** The DataStore file, under `files/datastore/`, encrypted with [KeystoreSessionCipher]. */
    const val STORE_FILE_NAME = "fc_session.json.enc"

    // MIGRATION ONLY: the old EncryptedSharedPreferences file and its keys. LegacySessionMigration
    // reads them once and then removes the file. Remove these in a later release, with security-crypto.
    const val PREFS_NAME = "fc_encrypted_session_prefs"
    const val KEY_AUTH_TOKEN = "fc_auth_token"
    const val KEY_USER_UID = "fc_user_uid"
    const val KEY_USER_EMAIL = "fc_user_email"
    const val KEY_DISPLAY_NAME = "fc_display_name"
    const val KEY_PHOTO_URL = "fc_photo_url"
    const val KEY_ACTIVE_CIRCLE_ID = "fc_active_circle_id"
}
