package com.fundcircle.app.data.datasource.local

import com.fundcircle.app.data.reports.ReportFileManager
import com.fundcircle.app.domain.repository.LocalDataEraser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * Clears exported CSVs and Firestore's offline cache, so no circle data stays on the phone after deleting
 * the account.
 * Firestore must be terminated first, so the app restarts straight after (see restartAfterAccountDeletion).
 */
class FirestoreLocalDataEraser @Inject constructor(
    private val firestore: FirebaseFirestore,
    private val reports: ReportFileManager
) : LocalDataEraser {
    override suspend fun eraseCachedData() {
        // Exported CSVs hold names and amounts too; they go first, as they don't depend on Firestore.
        reports.deleteAllReports()
        firestore.terminate().await()
        firestore.clearPersistence().await()
    }
}
