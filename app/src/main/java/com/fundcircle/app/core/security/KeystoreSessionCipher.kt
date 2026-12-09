package com.fundcircle.app.core.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [SessionCipher] backed by an AES-256 key that lives in the Android Keystore under [KEY_ALIAS].
 * The key never leaves the Keystore; it is created on the first write.
 *
 * A key can stop working: the Keystore may lose it (a restore onto another phone, a vendor bug) or
 * report it as invalid. Opening then fails, and the session store reads that as "no session", so the
 * person signs in again. Sealing replaces the whole stored value, so when the key fails while
 * sealing it is safe to drop it, make a new one and try once more.
 */
@Singleton
class KeystoreSessionCipher @Inject constructor() : SessionCipher {

    private val keyStore: KeyStore by lazy { KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) } }

    @Synchronized
    override fun encrypt(plaintext: ByteArray): ByteArray = keystoreCall {
        try {
            AesGcm.seal(existingKey() ?: createKey(), plaintext)
        } catch (_: GeneralSecurityException) {
            replaceKey(plaintext)
        } catch (_: ProviderException) {
            replaceKey(plaintext)
        }
    }

    @Synchronized
    override fun decrypt(sealed: ByteArray): ByteArray = keystoreCall {
        val key = existingKey() ?: throw GeneralSecurityException("No session key in the Keystore")
        AesGcm.open(key, sealed)
    }

    private fun replaceKey(plaintext: ByteArray): ByteArray {
        keyStore.deleteEntry(KEY_ALIAS)
        return AesGcm.seal(createKey(), plaintext)
    }

    /** The Keystore also fails with [ProviderException], a RuntimeException; report it as a [GeneralSecurityException]. */
    private inline fun <T> keystoreCall(block: () -> T): T = try {
        block()
    } catch (e: ProviderException) {
        throw GeneralSecurityException("Keystore failure", e)
    }

    private fun existingKey(): SecretKey? = keyStore.getKey(KEY_ALIAS, null) as? SecretKey

    private fun createKey(): SecretKey {
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            .apply { init(spec) }
            .generateKey()
    }

    companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val KEY_ALIAS = "fc_session_key"
    }
}
