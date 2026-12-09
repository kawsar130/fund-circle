package com.fundcircle.app.data.datasource.local

import com.fundcircle.app.core.files.ReportFileManager
import com.fundcircle.app.domain.repository.LocalDataEraser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

/**
 * Clears exported CSVs and Firestore's offline cache, so no circle data stays on the phone after signing
 * out or deleting the account (ADR 0010).
 * Firestore must be terminated first, so the app restarts straight after (see restartApp).
 */
class FirestoreLocalDataEraser @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val reports: ReportFileManager
) : LocalDataEraser {
    override suspend fun hasUnsyncedChanges(): Boolean = try {
        // Completes at once when nothing is pending, and as soon as pending writes reach the server.
        // Offline it never completes, so the wait is short. A check that fails counts as unsynced:
        // erasing on a guess could lose entries.
        // await() on a Task<Void> gives null, so the block returns Unit to tell "synced" from "timed out".
        withTimeoutOrNull(UNSYNCED_WAIT_MS) { firestore.waitForPendingWrites().await(); Unit } == null
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        true
    }

    override suspend fun eraseCachedData() {
        // Exported CSVs hold names and amounts too; they go first, as they don't depend on Firestore.
        reports.deleteAllReports()
        firestore.terminate().await()
        firestore.clearPersistence().await()
    }

    private companion object {
        const val UNSYNCED_WAIT_MS = 3_000L
    }
}
