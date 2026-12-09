package com.fundcircle.app.data.datasource.local

import android.content.SharedPreferences
import com.fundcircle.app.core.security.SessionKeys
import com.fundcircle.app.testutil.FakeSessionCipher
import com.fundcircle.app.testutil.InMemorySharedPreferences
import com.fundcircle.app.testutil.TestSessionStore
import com.fundcircle.app.testutil.aSession
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.security.GeneralSecurityException

/** The one-time move from the old EncryptedSharedPreferences file (ADR 0006). */
class LegacySessionMigrationTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val session = aSession(
        uid = "uid-123",
        email = "karim@fundcircle.app",
        displayName = "Karim Khan",
        photoUrl = "https://example.com/karim.png",
        idToken = "token-abc",
        activeCircleId = "fund-001",
    )

    /** The old file as the previous version left it; [prefs] null means its key is broken and it can't be opened. */
    private class FakeLegacySessionFile(var present: Boolean, private val prefs: SharedPreferences?) : LegacySessionFile {
        var opened = 0
        var erased = 0
        override fun exists() = present
        override fun open(): SharedPreferences {
            opened++
            return prefs ?: throw GeneralSecurityException("master key is gone")
        }
        override fun erase() {
            erased++
            present = false
        }
    }

    private fun oldPrefs(signedIn: Boolean = true, activeCircleId: String? = "fund-001") =
        InMemorySharedPreferences().apply {
            edit().apply {
                if (signedIn) {
                    putString(SessionKeys.KEY_USER_UID, "uid-123")
                    putString(SessionKeys.KEY_USER_EMAIL, "karim@fundcircle.app")
                    putString(SessionKeys.KEY_DISPLAY_NAME, "Karim Khan")
                    putString(SessionKeys.KEY_PHOTO_URL, "https://example.com/karim.png")
                    putString(SessionKeys.KEY_AUTH_TOKEN, "token-abc")
                }
                if (activeCircleId != null) putString(SessionKeys.KEY_ACTIVE_CIRCLE_ID, activeCircleId)
            }.commit()
        }

    private val stores = mutableListOf<TestSessionStore>()

    /** The Keystore key outlives launches, so every launch uses the same one. */
    private val cipher = FakeSessionCipher()

    /** One launch of the app: a fresh store on the same file, with the migration, and the data source on it. */
    private fun launch(legacy: LegacySessionFile, before: (TestSessionStore) -> Unit = {}): Pair<TestSessionStore, SessionLocalDataSourceImpl> {
        stores.forEach { it.close() }
        val store = TestSessionStore(tempFolder.root, cipher, migrations = listOf(LegacySessionMigration(legacy)))
        stores += store
        before(store)
        return store to SessionLocalDataSourceImpl(store.store, store.appScope)
    }

    @After
    fun tearDown() {
        stores.forEach { it.close() }
    }

    @Test
    fun aSignedInOldFile_keepsThePersonSignedInWithTheirCircle() {
        val legacy = FakeLegacySessionFile(present = true, prefs = oldPrefs())

        val (store, dataSource) = launch(legacy)

        assertThat(dataSource.getUserSession()).isEqualTo(session)
        assertThat(dataSource.getActiveCircleId()).isEqualTo("fund-001")
        assertThat(store.onDisk()).isEqualTo(StoredSession.from(session))
        assertThat(legacy.erased).isEqualTo(1)
    }

    @Test
    fun theOldFileIsRemovedOnlyAfterTheNewStoreIsWritten() {
        val legacy = object : LegacySessionFile {
            var onDiskAtErase: StoredSession? = null
            lateinit var store: TestSessionStore
            override fun exists() = onDiskAtErase == null
            override fun open() = oldPrefs()
            override fun erase() {
                onDiskAtErase = store.onDisk()
            }
        }

        launch(legacy) { legacy.store = it }

        assertThat(legacy.onDiskAtErase).isEqualTo(StoredSession.from(session))
    }

    @Test
    fun theNextLaunch_doesNotMigrateAgain() {
        val legacy = FakeLegacySessionFile(present = true, prefs = oldPrefs())
        launch(legacy)

        val (_, dataSource) = launch(legacy)

        assertThat(dataSource.getUserSession()).isEqualTo(session)
        assertThat(legacy.opened).isEqualTo(1)
        assertThat(legacy.erased).isEqualTo(1)
    }

    @Test
    fun aSignedOutOldFile_keepsOnlyTheRememberedCircle() {
        val legacy = FakeLegacySessionFile(present = true, prefs = oldPrefs(signedIn = false, activeCircleId = "fund-001"))

        val (_, dataSource) = launch(legacy)

        assertThat(dataSource.getUserSession()).isNull()
        assertThat(dataSource.getActiveCircleId()).isEqualTo("fund-001")
        assertThat(legacy.erased).isEqualTo(1)
    }

    @Test
    fun anEmptyOldFile_startsSignedOut_andIsRemoved() {
        val legacy = FakeLegacySessionFile(present = true, prefs = InMemorySharedPreferences())

        val (_, dataSource) = launch(legacy)

        assertThat(dataSource.getUserSession()).isNull()
        assertThat(legacy.erased).isEqualTo(1)
    }

    @Test
    fun anOldFileThatCannotBeOpened_startsSignedOut_andIsRemoved() {
        val legacy = FakeLegacySessionFile(present = true, prefs = null)

        val (_, dataSource) = launch(legacy)

        assertThat(dataSource.getUserSession()).isNull()
        assertThat(legacy.erased).isEqualTo(1)
    }

    @Test
    fun noOldFile_migratesNothing() {
        val legacy = FakeLegacySessionFile(present = false, prefs = oldPrefs())

        val (_, dataSource) = launch(legacy)

        assertThat(dataSource.getUserSession()).isNull()
        assertThat(legacy.opened).isEqualTo(0)
        assertThat(legacy.erased).isEqualTo(0)
    }

    @Test
    fun aSessionAlreadyInTheNewStore_isNotOverwrittenByALeftoverOldFile() {
        val newer = session.copy(uid = "uid-newer", activeCircleId = "fund-newer")
        val legacy = FakeLegacySessionFile(present = true, prefs = oldPrefs())

        val (_, dataSource) = launch(legacy) { it.writeFile(StoredSession.from(newer)) }

        assertThat(dataSource.getUserSession()).isEqualTo(newer)
        assertThat(legacy.erased).isEqualTo(1)
    }
}
