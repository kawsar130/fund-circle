package com.fundcircle.app.data.datasource.local

import android.util.Log
import androidx.datastore.core.DataStore
import com.fundcircle.app.core.common.ApplicationScope
import com.fundcircle.app.domain.model.UserSession
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The signed-in session, kept in memory for readers and saved to an encrypted DataStore (ADR 0006).
 *
 * Readers only ever see [current]. Saves update it at once and write to disk in the background on the
 * app scope; [clearSession] waits for its write.
 */
@Singleton
class SessionLocalDataSourceImpl @Inject constructor(
    private val store: DataStore<StoredSession>,
    @ApplicationScope private val appScope: CoroutineScope,
) : SessionLocalDataSource {

    // Read once, blocking, when Hilt first creates this: callers read the session synchronously
    // (getUserSession) and the first screen decides where to go from it, so it must be loaded before
    // anyone asks.
    private val current = MutableStateFlow(loadInitial())

    override fun getUserSession(): UserSession? = current.value.toUserSession()

    override fun observeUserSession(): Flow<UserSession?> =
        current.map { it.toUserSession() }.distinctUntilChanged()

    override fun saveUserSession(session: UserSession) {
        current.value = StoredSession.from(session)
        persistInBackground()
    }

    override suspend fun clearSession() {
        current.value = StoredSession.EMPTY
        // Waits for the write: after deleting an account the process ends straight away, and a write
        // still queued would be lost, so the next start would load the old session. A failed write
        // throws, so sign-out reports it and can be tried again.
        store.updateData { StoredSession.EMPTY }
    }

    override fun getActiveCircleId(): String? = current.value.activeCircleId

    override fun setActiveCircleId(fundId: String) {
        current.update { it.copy(activeCircleId = fundId) }
        persistInBackground()
    }

    override fun forgetActiveCircleId(fundId: String) {
        current.update { if (it.activeCircleId == fundId) it.copy(activeCircleId = null) else it }
        persistInBackground()
    }

    /**
     * Writes whatever is in memory when the write runs, not a snapshot from when it was asked for, so
     * writes that overlap still leave the latest value on disk.
     */
    private fun persistInBackground() {
        appScope.launch {
            try {
                store.updateData { current.value }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The value stays in memory and the next save writes it again.
                Log.w(TAG, "Session could not be saved", e)
            }
        }
    }

    private fun loadInitial(): StoredSession = try {
        runBlocking { store.data.first() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Damaged or undecryptable data is already replaced by the corruption handler; anything
        // else that stops the read (an I/O error) also starts signed out rather than crashing.
        Log.w(TAG, "Session could not be read", e)
        StoredSession.EMPTY
    }

    private companion object {
        const val TAG = "SessionLocalDataSource"
    }
}
