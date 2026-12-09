package com.fundcircle.app.testutil

import androidx.datastore.core.DataMigration
import com.fundcircle.app.core.security.SessionCipher
import com.fundcircle.app.data.datasource.local.SessionSerializer
import com.fundcircle.app.data.datasource.local.StoredSession
import com.fundcircle.app.data.datasource.local.createSessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import java.io.File

/**
 * The app's session DataStore on a file in [dir] (use a TemporaryFolder), with a software key in place
 * of the Keystore. [appScope] stands in for the app's @ApplicationScope. Call [close] after each test.
 */
class TestSessionStore(
    dir: File,
    val cipher: SessionCipher = FakeSessionCipher(),
    migrations: List<DataMigration<StoredSession>> = emptyList(),
) {
    val file = File(dir, "session.json.enc")
    private val storeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val store = createSessionStore(cipher, storeScope, migrations) { file }

    /** Puts [session] on disk before the store first reads, as an earlier run of the app would have. */
    fun writeFile(session: StoredSession, with: SessionCipher = cipher) = runBlocking {
        file.outputStream().use { SessionSerializer(with).writeTo(session, it) }
    }

    /**
     * What is on disk now, read straight from the file. No file reads as the empty session, as it does
     * in DataStore (which also skips a write that would change nothing).
     */
    fun onDisk(): StoredSession = runBlocking {
        if (!file.exists()) return@runBlocking StoredSession.EMPTY
        file.inputStream().use { SessionSerializer(cipher).readFrom(it) }
    }

    /** Waits for the writes the data source started in the background on [appScope]. */
    fun awaitBackgroundWrites() = runBlocking {
        appScope.coroutineContext.job.children.toList().joinAll()
    }

    /** Stops the store and waits until it has let go of the file, so a later store may open it. */
    fun close() = runBlocking {
        appScope.coroutineContext.job.cancelAndJoin()
        storeScope.coroutineContext.job.cancelAndJoin()
    }
}
