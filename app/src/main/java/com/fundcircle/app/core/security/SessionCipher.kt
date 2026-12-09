package com.fundcircle.app.core.security

import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts and decrypts the stored session. The app uses [KeystoreSessionCipher]; tests use a
 * software key, because the Android Keystore does not exist on the JVM.
 *
 * Both methods throw [GeneralSecurityException] when the data can't be sealed or opened (wrong key,
 * tampered or truncated bytes). Callers treat a failure to open as "no session".
 */
interface SessionCipher {
    fun encrypt(plaintext: ByteArray): ByteArray
    fun decrypt(sealed: ByteArray): ByteArray
}

/**
 * AES-GCM with a fresh IV for every write, stored in front of the ciphertext:
 *
 * `[format version: 1 byte][IV length: 1 byte][IV][ciphertext + 128-bit tag]`
 *
 * The cipher picks the IV itself (the Keystore requires that), and the 16-byte tag makes any
 * change to the bytes fail to open.
 */
object AesGcm {
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val FORMAT_VERSION: Byte = 1
    private const val TAG_BITS = 128

    fun seal(key: SecretKey, plaintext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext)
        return ByteBuffer.allocate(2 + iv.size + ciphertext.size)
            .put(FORMAT_VERSION)
            .put(iv.size.toByte())
            .put(iv)
            .put(ciphertext)
            .array()
    }

    fun open(key: SecretKey, sealed: ByteArray): ByteArray {
        if (sealed.size < 2) throw GeneralSecurityException("Sealed data is too short")
        if (sealed[0] != FORMAT_VERSION) throw GeneralSecurityException("Unknown format version ${sealed[0]}")
        val ivLength = sealed[1].toInt() and 0xFF
        if (ivLength == 0 || sealed.size < 2 + ivLength) throw GeneralSecurityException("Sealed data is truncated")
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, sealed, 2, ivLength))
        return cipher.doFinal(sealed, 2 + ivLength, sealed.size - 2 - ivLength)
    }
}
