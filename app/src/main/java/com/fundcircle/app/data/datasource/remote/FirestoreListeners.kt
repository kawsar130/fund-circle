package com.fundcircle.app.data.datasource.remote

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * The one way the data layer turns a Firestore snapshot listener into a Flow: a listener error
 * closes the flow (the repository maps it to a FundCircleError), and the listener is removed when
 * the flow is cancelled.
 *
 * Pass [MetadataChanges.INCLUDE] where the screen shows "Waiting to sync": the listener then
 * fires again when an offline write reaches the server. Leave it null otherwise.
 */
internal fun <T> Query.observeList(
    metadataChanges: MetadataChanges? = null,
    map: (DocumentSnapshot) -> T?
): Flow<List<T>> = callbackFlow {
    val onEvent = { snapshot: QuerySnapshot?, error: FirebaseFirestoreException? ->
        if (error != null) close(error) else trySend(snapshot?.documents?.mapNotNull(map).orEmpty())
    }
    val registration = if (metadataChanges != null) {
        addSnapshotListener(metadataChanges) { snapshot, error -> onEvent(snapshot, error) }
    } else {
        addSnapshotListener { snapshot, error -> onEvent(snapshot, error) }
    }
    awaitClose { registration.remove() }
}

/**
 * As [observeList], for one document. [map] gets the snapshot (or null) and decides what a
 * missing document means; most callers return null when `!snapshot.exists()`.
 */
internal fun <T> DocumentReference.observeDocument(
    metadataChanges: MetadataChanges? = null,
    map: (DocumentSnapshot?) -> T?
): Flow<T?> = callbackFlow {
    val onEvent = { snapshot: DocumentSnapshot?, error: FirebaseFirestoreException? ->
        if (error != null) close(error) else trySend(map(snapshot))
    }
    val registration = if (metadataChanges != null) {
        addSnapshotListener(metadataChanges) { snapshot, error -> onEvent(snapshot, error) }
    } else {
        addSnapshotListener { snapshot, error -> onEvent(snapshot, error) }
    }
    awaitClose { registration.remove() }
}
