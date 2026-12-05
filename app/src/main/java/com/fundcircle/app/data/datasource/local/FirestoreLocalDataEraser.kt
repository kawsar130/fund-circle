package com.fundcircle.app.data.datasource.local

import com.fundcircle.app.domain.repository.LocalDataEraser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import javax.inject.Inject

/**
 * Clears Firestore's offline cache, so no circle data stays on the phone after deleting the account.
 * Firestore must be terminated first, so the app restarts straight after (see restartAfterAccountDeletion).
 */
class FirestoreLocalDataEraser @Inject constructor(
    private val firestore: FirebaseFirestore
) : LocalDataEraser {
    override suspend fun eraseCachedData() {
        firestore.terminate().await()
        firestore.clearPersistence().await()
    }
}
