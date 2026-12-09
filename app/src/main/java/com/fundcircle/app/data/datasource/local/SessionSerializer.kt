package com.fundcircle.app.data.datasource.local

import androidx.datastore.core.CorruptionException
import androidx.datastore.core.Serializer
import com.fundcircle.app.core.security.SessionCipher
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException

/**
 * DataStore serializer for [StoredSession]: JSON, encrypted with [SessionCipher].
 *
 * Bytes that can't be decrypted (a lost or replaced Keystore key, a damaged file) or decoded throw
 * [CorruptionException]. The store's ReplaceFileCorruptionHandler then swaps in [StoredSession.EMPTY],
 * so a bad file reads as "no session" and the person signs in again; it never crashes the app.
 */
class SessionSerializer(private val cipher: SessionCipher) : Serializer<StoredSession> {

    private val json = Json { ignoreUnknownKeys = true }

    override val defaultValue: StoredSession = StoredSession.EMPTY

    override suspend fun readFrom(input: InputStream): StoredSession {
        val sealed = input.readBytes()
        if (sealed.isEmpty()) return defaultValue
        return try {
            json.decodeFromString(StoredSession.serializer(), cipher.decrypt(sealed).decodeToString())
        } catch (e: GeneralSecurityException) {
            throw CorruptionException("Session could not be decrypted", e)
        } catch (e: SerializationException) {
            throw CorruptionException("Session could not be decoded", e)
        } catch (e: IllegalArgumentException) {
            throw CorruptionException("Session could not be decoded", e)
        }
    }

    override suspend fun writeTo(t: StoredSession, output: OutputStream) {
        val plaintext = json.encodeToString(StoredSession.serializer(), t).encodeToByteArray()
        output.write(cipher.encrypt(plaintext))
    }
}
