package com.fundcircle.app.data.datasource.remote

import com.google.android.gms.tasks.TaskCompletionSource
import com.fundcircle.app.core.common.WriteRejections
import com.fundcircle.app.domain.model.WriteKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.data.dto.FundCircleDto
import com.fundcircle.app.data.dto.CircleMemberDto
import com.google.android.gms.tasks.Tasks
import com.google.common.truth.Truth.assertThat
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.WriteBatch
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test

class FundRemoteDataSourceImplTest {

    private val firestore: FirebaseFirestore = mockk(relaxed = true)
    private val batch: WriteBatch = mockk(relaxed = true)
    private val countsCollection: CollectionReference = mockk(relaxed = true)
    private val countDoc: DocumentReference = mockk(relaxed = true)
    private val networkMonitor: NetworkMonitor = mockk()
    private val rejections = WriteRejections()
    private val incremented = mutableListOf<Long>()

    private lateinit var dataSource: FundRemoteDataSourceImpl

    @Before
    fun setUp() {
        mockkStatic(FieldValue::class)
        every { FieldValue.increment(any<Long>()) } answers {
            incremented += firstArg<Long>()
            mockk(name = "increment(${firstArg<Long>()})")
        }
        every { firestore.batch() } returns batch
        every { firestore.collection("circle_counts") } returns countsCollection
        every { countsCollection.document("creator@example.com") } returns countDoc
        every { batch.commit() } returns Tasks.forResult(null)
        every { networkMonitor.isOnline } returns MutableStateFlow(true)

        dataSource = FundRemoteDataSourceImpl(firestore, networkMonitor, rejections)
    }

    @After
    fun tearDown() {
        unmockkStatic(FieldValue::class)
    }

    @Test
    fun createCircle_raisesTheCreatorsCircleCount_inTheSameBatch() = runTest {
        val countUpdate = slot<Map<String, Any>>()
        every { batch.set(countDoc, capture(countUpdate), SetOptions.merge()) } returns batch

        val result = dataSource.createCircle(
            FundCircleDto(fundId = "f-new", memberEmails = listOf("creator@example.com")),
            CircleMemberDto(userId = "uid-1", email = "Creator@Example.com")
        )

        assertThat(result.isSuccess).isTrue()
        assertThat(countUpdate.captured.keys).containsExactly("count", "lastFundId")
        assertThat(countUpdate.captured["lastFundId"]).isEqualTo("f-new")
        assertThat(incremented).contains(1L)
        verify(exactly = 1) { batch.commit() }
    }

    private suspend fun lateRefusal(): WriteKind? = withTimeoutOrNull(100) { rejections.rejected.first() }

    @Test
    fun createCircle_thatTheServerRefusesAfterTheWait_isReportedAsANewCircle() = runTest {
        val commit = TaskCompletionSource<Void>()
        every { batch.commit() } returns commit.task

        dataSource.createCircle(
            FundCircleDto(fundId = "f-new", memberEmails = listOf("creator@example.com")),
            CircleMemberDto(userId = "uid-1", email = "creator@example.com")
        )
        commit.setException(IllegalStateException("PERMISSION_DENIED"))

        assertThat(lateRefusal()).isEqualTo(WriteKind.NEW_CIRCLE)
    }
}
