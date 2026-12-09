package com.fundcircle.app.data.datasource.local

import com.fundcircle.app.core.files.ReportFileManager
import com.fundcircle.app.domain.model.ReportType
import com.google.android.gms.tasks.TaskCompletionSource
import com.google.android.gms.tasks.Tasks
import com.google.common.truth.Truth.assertThat
import com.google.firebase.firestore.FirebaseFirestore
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.io.File

@RunWith(RobolectricTestRunner::class)
class FirestoreLocalDataEraserTest {

    private val context = RuntimeEnvironment.getApplication()
    private val reports = ReportFileManager(context)
    private val firestore: FirebaseFirestore = mockk {
        every { terminate() } returns Tasks.forResult(null)
        every { clearPersistence() } returns Tasks.forResult(null)
    }

    // Exported CSVs (names, amounts) stayed in the app's cache after the account was deleted.
    @Test
    fun deletingTheAccount_removesExportedFiles_andFirestoresCache() = runTest {
        val report = reports.saveCsvToCache("Land fund", ReportType.values().first(), "Date,Amount\n2026-12-01,500\n")
        val legacy = File(context.cacheDir, "exports/old.csv").apply { parentFile?.mkdirs(); writeText("x") }
        val unrelated = File(context.cacheDir, "image_cache/keep.png").apply { parentFile?.mkdirs(); writeText("x") }

        FirestoreLocalDataEraser(firestore, reports).eraseCachedData()

        assertThat(report.exists()).isFalse()
        assertThat(legacy.exists()).isFalse()
        assertThat(unrelated.exists()).isTrue()
        verify { firestore.terminate() }
        verify { firestore.clearPersistence() }
    }

    @Test
    fun noPendingWrites_meansNothingUnsynced() = runTest {
        every { firestore.waitForPendingWrites() } returns Tasks.forResult(null)

        assertThat(FirestoreLocalDataEraser(firestore, reports).hasUnsyncedChanges()).isFalse()
    }

    @Test
    fun writesThatDoNotSyncInTime_areUnsynced() = runTest {
        // Offline, or a slow server: the task never completes while we wait.
        every { firestore.waitForPendingWrites() } returns TaskCompletionSource<Void>().task

        assertThat(FirestoreLocalDataEraser(firestore, reports).hasUnsyncedChanges()).isTrue()
    }

    @Test
    fun aFailedCheck_countsAsUnsynced() = runTest {
        // Never treat a failed read as "nothing to lose" (AGENTS.md pitfalls).
        every { firestore.waitForPendingWrites() } returns Tasks.forException(IllegalStateException("terminated"))

        assertThat(FirestoreLocalDataEraser(firestore, reports).hasUnsyncedChanges()).isTrue()
    }
}
