package com.fundcircle.app.data.datasource.local

import androidx.datastore.core.CorruptionException
import com.fundcircle.app.testutil.FakeSessionCipher
import com.fundcircle.app.testutil.aSession
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class SessionSerializerTest {

    private val cipher = FakeSessionCipher()
    private val serializer = SessionSerializer(cipher)

    private val stored = StoredSession.from(
        aSession(
            uid = "uid-123",
            email = "karim@fundcircle.app",
            displayName = "Karim Khan",
            photoUrl = "https://example.com/karim.png",
            idToken = "token-abc",
            activeCircleId = "fund-001",
        )
    )

    private suspend fun write(value: StoredSession, with: SessionSerializer = serializer): ByteArray =
        ByteArrayOutputStream().also { with.writeTo(value, it) }.toByteArray()

    private suspend fun read(bytes: ByteArray): StoredSession = serializer.readFrom(ByteArrayInputStream(bytes))

    private suspend fun assertCorrupt(bytes: ByteArray) {
        val error = runCatching { read(bytes) }.exceptionOrNull()
        assertThat(error).isInstanceOf(CorruptionException::class.java)
    }

    @Test
    fun roundTrip_readsBackEveryField() = runTest {
        assertThat(read(write(stored))).isEqualTo(stored)
    }

    @Test
    fun roundTrip_keepsAnActiveCircleWithNoOneSignedIn() = runTest {
        val circleOnly = StoredSession.EMPTY.copy(activeCircleId = "fund-001")

        assertThat(read(write(circleOnly))).isEqualTo(circleOnly)
    }

    @Test
    fun emptyFile_readsAsNoSession() = runTest {
        assertThat(read(ByteArray(0))).isEqualTo(StoredSession.EMPTY)
        assertThat(serializer.defaultValue.toUserSession()).isNull()
    }

    @Test
    fun write_storesNoPlainText_andUsesAFreshIvEachTime() = runTest {
        val first = write(stored)
        val second = write(stored)

        assertThat(String(first, Charsets.ISO_8859_1)).doesNotContain("karim@fundcircle.app")
        assertThat(String(first, Charsets.ISO_8859_1)).doesNotContain("token-abc")
        assertThat(first).isNotEqualTo(second)
    }

    @Test
    fun corruptBytes_throwCorruptionException() = runTest {
        assertCorrupt("not a session".toByteArray())
    }

    @Test
    fun aChangedByte_throwsCorruptionException() = runTest {
        val bytes = write(stored)
        bytes[bytes.size - 1] = (bytes[bytes.size - 1].toInt() xor 1).toByte()

        assertCorrupt(bytes)
    }

    @Test
    fun dataSealedWithAnotherKey_throwsCorruptionException() = runTest {
        // What a lost or replaced Keystore key looks like: the bytes are intact but this key can't open them.
        val bytes = write(stored, with = SessionSerializer(FakeSessionCipher()))

        assertCorrupt(bytes)
    }

    @Test
    fun decryptedBytesThatAreNotASession_throwCorruptionException() = runTest {
        val bytes = cipher.encrypt("""{"uid": 42""".toByteArray())

        assertCorrupt(bytes)
    }

    @Test
    fun fieldsAddedByALaterVersion_areIgnored() = runTest {
        val bytes = cipher.encrypt("""{"uid":"uid-123","email":"karim@fundcircle.app","later":true}""".toByteArray())

        assertThat(read(bytes).toUserSession()?.uid).isEqualTo("uid-123")
    }
}
