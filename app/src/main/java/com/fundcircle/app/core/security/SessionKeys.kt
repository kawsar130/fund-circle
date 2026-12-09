package com.fundcircle.app.core.security

/**
 * Where the signed-in session is kept on the device (API Specification § 2, ADR 0006).
 */
object SessionKeys {
    /** The DataStore file, under `files/datastore/`, encrypted with [KeystoreSessionCipher]. */
    const val STORE_FILE_NAME = "fc_session.json.enc"
}
