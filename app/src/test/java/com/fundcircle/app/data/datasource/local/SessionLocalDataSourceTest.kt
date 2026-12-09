package com.fundcircle.app.data.datasource.local

import app.cash.turbine.test
import com.fundcircle.app.testutil.FakeSessionCipher
import com.fundcircle.app.testutil.TestSessionStore
import com.fundcircle.app.testutil.aSession
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SessionLocalDataSourceTest {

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

    private val stores = mutableListOf<TestSessionStore>()

    private fun newStore(): TestSessionStore = TestSessionStore(tempFolder.root).also { stores += it }

    private fun dataSourceOn(store: TestSessionStore) = SessionLocalDataSourceImpl(store.store, store.appScope)

    @After
    fun tearDown() {
        stores.forEach { it.close() }
    }

    @Test
    fun noFile_startsSignedOut() {
        val dataSource = dataSourceOn(newStore())

        assertThat(dataSource.getUserSession()).isNull()
        assertThat(dataSource.getActiveCircleId()).isNull()
    }

    @Test
    fun aSavedSession_isLoadedWhenCreated() {
        val store = newStore()
        store.writeFile(StoredSession.from(session))

        val dataSource = dataSourceOn(store)

        assertThat(dataSource.getUserSession()).isEqualTo(session)
        assertThat(dataSource.getActiveCircleId()).isEqualTo("fund-001")
    }

    @Test
    fun saveUserSession_updatesMemoryAtOnce_andWritesItToDisk() {
        val store = newStore()
        val dataSource = dataSourceOn(store)

        dataSource.saveUserSession(session)

        assertThat(dataSource.getUserSession()).isEqualTo(session)
        store.awaitBackgroundWrites()
        assertThat(store.onDisk()).isEqualTo(StoredSession.from(session))
    }

    @Test
    fun saveUserSession_withNullPhotoUrl_storesNoPhoto() {
        val store = newStore()
        store.writeFile(StoredSession.from(session))
        val dataSource = dataSourceOn(store)

        dataSource.saveUserSession(session.copy(photoUrl = null))

        assertThat(dataSource.getUserSession()?.photoUrl).isNull()
        store.awaitBackgroundWrites()
        assertThat(store.onDisk().photoUrl).isNull()
    }

    @Test
    fun manySavesInARow_leaveTheLastOnDisk() {
        val store = newStore()
        val dataSource = dataSourceOn(store)

        (1..20).forEach { dataSource.setActiveCircleId("fund-$it") }

        store.awaitBackgroundWrites()
        assertThat(store.onDisk().activeCircleId).isEqualTo("fund-20")
    }

    @Test
    fun clearSession_isOnDiskWhenItReturns() = runTest {
        val store = newStore()
        store.writeFile(StoredSession.from(session))
        val dataSource = dataSourceOn(store)

        dataSource.clearSession()

        // No waiting for background writes: account deletion ends the process right after this returns.
        assertThat(dataSource.getUserSession()).isNull()
        assertThat(dataSource.getActiveCircleId()).isNull()
        assertThat(store.onDisk()).isEqualTo(StoredSession.EMPTY)
    }

    @Test
    fun clearSession_rightAfterASave_staysCleared() = runTest {
        val store = newStore()
        val dataSource = dataSourceOn(store)
        dataSource.saveUserSession(session)

        dataSource.clearSession()

        store.awaitBackgroundWrites()
        assertThat(dataSource.getUserSession()).isNull()
        assertThat(store.onDisk()).isEqualTo(StoredSession.EMPTY)
    }

    @Test
    fun setActiveCircleId_updatesTheSessionAndDisk() {
        val store = newStore()
        val dataSource = dataSourceOn(store)
        dataSource.saveUserSession(session.copy(activeCircleId = null))

        dataSource.setActiveCircleId("fund-active-999")

        assertThat(dataSource.getActiveCircleId()).isEqualTo("fund-active-999")
        assertThat(dataSource.getUserSession()?.activeCircleId).isEqualTo("fund-active-999")
        store.awaitBackgroundWrites()
        assertThat(store.onDisk().activeCircleId).isEqualTo("fund-active-999")
    }

    @Test
    fun forgetActiveCircleId_clearsThatCircle_inMemoryAndOnDisk() {
        val store = newStore()
        val dataSource = dataSourceOn(store)
        dataSource.saveUserSession(session)

        dataSource.forgetActiveCircleId("fund-001")

        assertThat(dataSource.getActiveCircleId()).isNull()
        assertThat(dataSource.getUserSession()?.uid).isEqualTo("uid-123")
        store.awaitBackgroundWrites()
        assertThat(store.onDisk().activeCircleId).isNull()
    }

    @Test
    fun forgetActiveCircleId_ofAnotherCircle_keepsTheRememberedOne() {
        val dataSource = dataSourceOn(newStore())
        dataSource.saveUserSession(session)

        dataSource.forgetActiveCircleId("fund-other")

        assertThat(dataSource.getActiveCircleId()).isEqualTo("fund-001")
    }

    @Test
    fun setActiveCircleId_whenSignedOut_isKeptWithoutASession() {
        val dataSource = dataSourceOn(newStore())

        dataSource.setActiveCircleId("fund-active-999")

        assertThat(dataSource.getActiveCircleId()).isEqualTo("fund-active-999")
        assertThat(dataSource.getUserSession()).isNull()
    }

    @Test
    fun observeUserSession_emitsSavesAndClears() = runTest {
        val dataSource = dataSourceOn(newStore())

        dataSource.observeUserSession().test {
            assertThat(awaitItem()).isNull()
            dataSource.saveUserSession(session)
            assertThat(awaitItem()).isEqualTo(session)
            dataSource.clearSession()
            assertThat(awaitItem()).isNull()
        }
    }

    @Test
    fun aDamagedFile_startsSignedOut() {
        val store = newStore()
        store.file.writeBytes("not a session".toByteArray())

        val dataSource = dataSourceOn(store)

        assertThat(dataSource.getUserSession()).isNull()
        assertThat(store.onDisk()).isEqualTo(StoredSession.EMPTY)
    }

    @Test
    fun aFileSealedWithAnotherKey_startsSignedOut_andCanSignInAgain() {
        // A lost or replaced Keystore key: the old bytes can no longer be opened.
        val store = newStore()
        store.writeFile(StoredSession.from(session), with = FakeSessionCipher())
        val dataSource = dataSourceOn(store)

        assertThat(dataSource.getUserSession()).isNull()

        dataSource.saveUserSession(session)
        store.awaitBackgroundWrites()
        assertThat(store.onDisk()).isEqualTo(StoredSession.from(session))
    }
}
