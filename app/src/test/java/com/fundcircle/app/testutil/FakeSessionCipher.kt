package com.fundcircle.app.testutil

import com.fundcircle.app.core.security.AesGcm
import com.fundcircle.app.core.security.SessionCipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * [SessionCipher] for JVM tests, where the Android Keystore doesn't exist: the same AES-GCM format as
 * the app, with a software key. Two instances have different keys, so one can't open the other's data.
 */
class FakeSessionCipher(
    private val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey(),
) : SessionCipher {
    override fun encrypt(plaintext: ByteArray): ByteArray = AesGcm.seal(key, plaintext)
    override fun decrypt(sealed: ByteArray): ByteArray = AesGcm.open(key, sealed)
}
