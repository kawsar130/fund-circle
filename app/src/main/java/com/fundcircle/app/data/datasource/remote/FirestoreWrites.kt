package com.fundcircle.app.data.datasource.remote

import com.fundcircle.app.core.common.WriteRejections
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.domain.model.WriteKind
import com.fundcircle.app.domain.model.WriteStatus
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executor

private const val WRITE_ACK_TIMEOUT_MS = 4_000L
private const val NETWORK_CHECK_TIMEOUT_MS = 500L

/** Runs the failure listener on whichever thread completes the commit; it only queues a notice. */
private val runAtOnce = Executor { it.run() }

/**
 * Firestore applies a write to the local cache at once, but the commit task
 * only completes when the server acknowledges it. Waiting for it offline
 * would leave the UI spinning, so offline writes, and writes the server
 * hasn't acknowledged within [WRITE_ACK_TIMEOUT_MS], are reported as
 * pending and sync in the background (Invariant 5). A server rejection
 * that arrives in time is still thrown. One that arrives later, when the
 * screen has already said the change was saved, goes to [rejections] as
 * [kind], so the app can say the change was lost.
 */
internal suspend fun Task<Void>.awaitSyncOrQueue(
    networkMonitor: NetworkMonitor,
    rejections: WriteRejections,
    kind: WriteKind
): WriteStatus {
    val status = if (!networkMonitor.isOnlineNow()) {
        WriteStatus.PENDING_SYNC
    } else {
        withTimeoutOrNull(WRITE_ACK_TIMEOUT_MS) {
            await()
            WriteStatus.SYNCED
        } ?: WriteStatus.PENDING_SYNC
    }
    if (status == WriteStatus.PENDING_SYNC) {
        addOnFailureListener(runAtOnce) { rejections.report(kind) }
    }
    return status
}

/** Current connectivity; assumes online if the monitor doesn't answer quickly. */
internal suspend fun NetworkMonitor.isOnlineNow(): Boolean =
    withTimeoutOrNull(NETWORK_CHECK_TIMEOUT_MS) { isOnline.first() } ?: true
