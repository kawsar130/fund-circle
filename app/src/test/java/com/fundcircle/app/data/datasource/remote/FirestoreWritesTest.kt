package com.fundcircle.app.data.datasource.remote

import com.fundcircle.app.core.common.WriteRejections
import com.fundcircle.app.domain.model.WriteKind
import com.fundcircle.app.domain.model.WriteStatus
import com.fundcircle.app.testutil.FakeNetworkMonitor
import com.google.android.gms.tasks.TaskCompletionSource
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Test

class FirestoreWritesTest {

    private val networkMonitor = FakeNetworkMonitor()
    private val rejections = WriteRejections()
    private val commit = TaskCompletionSource<Void>()

    private suspend fun nextNotice(): WriteKind? = withTimeoutOrNull(100) { rejections.rejected.first() }

    @Test
    fun aWriteQueuedOffline_thatTheServerLaterRefuses_isReported() = runTest {
        networkMonitor.online.value = false

        val status = commit.task.awaitSyncOrQueue(networkMonitor, rejections, WriteKind.DEPOSIT)
        commit.setException(IllegalStateException("PERMISSION_DENIED"))

        assertThat(status).isEqualTo(WriteStatus.PENDING_SYNC)
        assertThat(nextNotice()).isEqualTo(WriteKind.DEPOSIT)
    }

    @Test
    fun aWriteTheServerDoesNotAnswerInTime_thatItLaterRefuses_isReported() = runTest {
        val status = commit.task.awaitSyncOrQueue(networkMonitor, rejections, WriteKind.LEAVE)
        commit.setException(IllegalStateException("PERMISSION_DENIED"))

        assertThat(status).isEqualTo(WriteStatus.PENDING_SYNC)
        assertThat(nextNotice()).isEqualTo(WriteKind.LEAVE)
    }

    @Test
    fun aWriteQueuedOffline_thatTheServerLaterAccepts_isNotReported() = runTest {
        networkMonitor.online.value = false

        commit.task.awaitSyncOrQueue(networkMonitor, rejections, WriteKind.EXPENSE)
        commit.setResult(null)

        assertThat(nextNotice()).isNull()
    }

    @Test
    fun aRefusalThatArrivesInTime_isThrownToTheScreen_notReportedAgain() = runTest {
        commit.setException(IllegalStateException("PERMISSION_DENIED"))

        val thrown = runCatching { commit.task.awaitSyncOrQueue(networkMonitor, rejections, WriteKind.LOCK) }

        assertThat(thrown.exceptionOrNull()).isInstanceOf(IllegalStateException::class.java)
        assertThat(nextNotice()).isNull()
    }

    @Test
    fun aWriteTheServerAcceptsInTime_isSynced() = runTest {
        commit.setResult(null)

        val status = commit.task.awaitSyncOrQueue(networkMonitor, rejections, WriteKind.NEW_MEMBER)

        assertThat(status).isEqualTo(WriteStatus.SYNCED)
        assertThat(nextNotice()).isNull()
    }
}
