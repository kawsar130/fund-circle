package com.fundcircle.app.data.datasource.remote

import com.google.android.gms.tasks.TaskCompletionSource
import com.fundcircle.app.core.common.WriteRejections
import com.fundcircle.app.domain.model.WriteKind
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import com.fundcircle.app.core.network.NetworkMonitor
import com.google.android.gms.tasks.Tasks
import com.google.common.truth.Truth.assertThat
import com.google.firebase.firestore.CollectionReference
import com.fundcircle.app.data.dto.CircleMemberDto
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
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

class MemberRemoteDataSourceImplTest {

    private val firestore: FirebaseFirestore = mockk(relaxed = true)
    private val batch: WriteBatch = mockk(relaxed = true)
    private val fundsCollection: CollectionReference = mockk(relaxed = true)
    private val fundDoc: DocumentReference = mockk(relaxed = true)
    private val membersCollection: CollectionReference = mockk(relaxed = true)
    private val memberDoc: DocumentReference = mockk(relaxed = true)
    private val countsCollection: CollectionReference = mockk(relaxed = true)
    private val countDoc: DocumentReference = mockk(relaxed = true)
    private val networkMonitor: NetworkMonitor = mockk()
    private val rejections = WriteRejections()
    private val arrayRemoved = mutableListOf<List<Any?>>()
    private val incremented = mutableListOf<Long>()

    private lateinit var dataSource: MemberRemoteDataSourceImpl

    private val fundId = "fund-test-100"
    // Invited members' documents are keyed by a generated ID, not their Auth UID.
    private val memberDocId = "invite-uuid-9"

    @Before
    fun setUp() {
        mockkStatic(FieldValue::class)
        every { FieldValue.arrayRemove(*anyVararg()) } answers {
            @Suppress("UNCHECKED_CAST")
            val values = (args[0] as Array<Any?>).toList()
            arrayRemoved += values
            mockk(name = "arrayRemove($values)")
        }
        every { FieldValue.increment(any<Long>()) } answers {
            incremented += firstArg<Long>()
            mockk(name = "increment(${firstArg<Long>()})")
        }
        every { firestore.batch() } returns batch
        every { firestore.collection("funds") } returns fundsCollection
        every { fundsCollection.document(fundId) } returns fundDoc
        every { fundDoc.collection("members") } returns membersCollection
        every { membersCollection.document(memberDocId) } returns memberDoc
        every { firestore.collection("circle_counts") } returns countsCollection
        every { countsCollection.document("member@example.com") } returns countDoc
        every { batch.commit() } returns Tasks.forResult(null)
        every { networkMonitor.isOnline } returns MutableStateFlow(true)

        dataSource = MemberRemoteDataSourceImpl(firestore, networkMonitor, rejections)
    }

    @After
    fun tearDown() {
        unmockkStatic(FieldValue::class)
    }

    @Test
    fun leaveCircle_marksMemberLeftAndTakesTheirEmailOffTheCircle_inOneBatch() = runTest {
        val memberUpdate = slot<Map<String, Any>>()
        val fundUpdate = slot<Map<String, Any>>()
        every { batch.update(memberDoc, capture(memberUpdate)) } returns batch
        every { batch.update(fundDoc, capture(fundUpdate)) } returns batch

        val result = dataSource.leaveCircle(fundId, memberDocId, "member@example.com", memberCountChange = -1)

        assertThat(result.isSuccess).isTrue()
        // The member document stays, marked LEFT, so the record keeps their history.
        assertThat(memberUpdate.captured["status"]).isEqualTo("LEFT")
        assertThat(memberUpdate.captured.keys).containsExactly("status", "lastActiveAt")
        // Your circles and the five-circle limit query memberEmails, so the email comes off it,
        // and Your circles' "2 members" comes from memberCount, so that drops by one.
        assertThat(fundUpdate.captured.keys).containsExactly("memberEmails", "memberCount", "updatedAt")
        assertThat(incremented).containsExactly(-1L, -1L) // memberCount and the circle count
        assertThat(arrayRemoved).containsExactly(listOf("member@example.com"))
        verify(exactly = 1) { batch.commit() }
        verify(exactly = 0) { memberDoc.update(any<Map<String, Any>>()) }
        verify(exactly = 0) { fundDoc.update(any<Map<String, Any>>()) }
    }

    @Test
    fun leaveCircle_whenAlreadyOffTheCount_leavesMemberCountAlone() = runTest {
        val fundUpdate = slot<Map<String, Any>>()
        every { batch.update(fundDoc, capture(fundUpdate)) } returns batch

        dataSource.leaveCircle(fundId, memberDocId, "member@example.com", memberCountChange = 0)

        assertThat(fundUpdate.captured.keys).containsExactly("memberEmails", "updatedAt")
    }

    @Test
    fun leaveCircle_removesTheStoredLowerCaseEmail() = runTest {
        dataSource.leaveCircle(fundId, memberDocId, "Member@Example.com", memberCountChange = -1)

        assertThat(arrayRemoved.single()).contains("member@example.com")
    }

    @Test
    fun leaveCircle_reportsAFailedCommit() = runTest {
        every { batch.commit() } returns Tasks.forException(IllegalStateException("denied"))

        val result = dataSource.leaveCircle(fundId, memberDocId, "member@example.com", memberCountChange = -1)

        assertThat(result.isFailure).isTrue()
    }

    @Test
    fun toggleMemberStatus_movesStatusAndMemberCount_inOneBatch() = runTest {
        val memberUpdate = slot<Map<String, Any>>()
        val fundUpdate = slot<Map<String, Any>>()
        every { batch.update(memberDoc, capture(memberUpdate)) } returns batch
        every { batch.update(fundDoc, capture(fundUpdate)) } returns batch

        val result = dataSource.toggleMemberStatus(
            fundId, memberDocId, "member@example.com", "INACTIVE", memberCountChange = -1, circleChange = 0
        )

        assertThat(result.isSuccess).isTrue()
        assertThat(memberUpdate.captured["status"]).isEqualTo("INACTIVE")
        assertThat(fundUpdate.captured.keys).containsExactly("memberCount", "updatedAt")
        assertThat(incremented).containsExactly(-1L)
        verify(exactly = 0) { batch.set(countDoc, any<Map<String, Any>>(), any<SetOptions>()) }
        verify(exactly = 1) { batch.commit() }
        verify(exactly = 0) { memberDoc.update(any<Map<String, Any>>()) }
    }

    @Test
    fun toggleMemberStatus_withNoCountChange_writesOnlyTheMember() = runTest {
        every { batch.update(memberDoc, any<Map<String, Any>>()) } returns batch

        dataSource.toggleMemberStatus(fundId, memberDocId, "member@example.com", "ACTIVE", memberCountChange = 0, circleChange = 0)

        verify(exactly = 1) { batch.update(memberDoc, any<Map<String, Any>>()) }
        verify(exactly = 0) { batch.update(fundDoc, any<Map<String, Any>>()) }
        verify(exactly = 1) { batch.commit() }
    }

    @Test
    fun toggleMemberStatus_markingLeft_takesTheEmailOffAndLowersTheirCircleCount_inOneBatch() = runTest {
        val fundUpdate = slot<Map<String, Any>>()
        val countUpdate = slot<Map<String, Any>>()
        every { batch.update(fundDoc, capture(fundUpdate)) } returns batch
        every { batch.set(countDoc, capture(countUpdate), SetOptions.merge()) } returns batch

        val result = dataSource.toggleMemberStatus(
            fundId, memberDocId, "Member@Example.com", "LEFT", memberCountChange = -1, circleChange = -1
        )

        assertThat(result.isSuccess).isTrue()
        assertThat(fundUpdate.captured.keys).containsExactly("memberCount", "memberEmails", "updatedAt")
        assertThat(arrayRemoved.single()).contains("member@example.com")
        assertThat(countUpdate.captured["lastFundId"]).isEqualTo(fundId)
        assertThat(incremented).containsExactly(-1L, -1L) // memberCount and the circle count
        verify(exactly = 1) { batch.commit() }
    }

    @Test
    fun toggleMemberStatus_reactivatingSomeoneWhoLeft_putsTheEmailBackAndRaisesTheirCircleCount() = runTest {
        val fundUpdate = slot<Map<String, Any>>()
        every { batch.update(fundDoc, capture(fundUpdate)) } returns batch
        every { batch.set(countDoc, any<Map<String, Any>>(), SetOptions.merge()) } returns batch
        every { FieldValue.arrayUnion(*anyVararg()) } returns mockk(name = "arrayUnion")

        dataSource.toggleMemberStatus(fundId, memberDocId, "member@example.com", "ACTIVE", memberCountChange = 1, circleChange = 1)

        // Someone else is on the circle again, so it is shared for good (its history can't be deleted).
        assertThat(fundUpdate.captured.keys).containsExactly("memberCount", "memberEmails", "hadOtherMembers", "updatedAt")
        assertThat(fundUpdate.captured["hadOtherMembers"]).isEqualTo(true)
        assertThat(incremented).containsExactly(1L, 1L)
        verify(exactly = 1) { FieldValue.arrayUnion("member@example.com") }
        verify(exactly = 1) { batch.set(countDoc, any<Map<String, Any>>(), SetOptions.merge()) }
    }

    @Test
    fun leaveCircle_lowersTheirCircleCount_inTheSameBatch() = runTest {
        val countUpdate = slot<Map<String, Any>>()
        every { batch.set(countDoc, capture(countUpdate), SetOptions.merge()) } returns batch

        dataSource.leaveCircle(fundId, memberDocId, "Member@Example.com", memberCountChange = -1)

        // The five-circle limit reads this count, so it drops with the email in one write.
        assertThat(countUpdate.captured.keys).containsExactly("count", "lastFundId")
        assertThat(countUpdate.captured["lastFundId"]).isEqualTo(fundId)
        assertThat(incremented).contains(-1L)
        verify(exactly = 1) { batch.commit() }
    }

    @Test
    fun inviteMember_raisesTheirCircleCount_inTheSameBatch() = runTest {
        val countUpdate = slot<Map<String, Any>>()
        every { membersCollection.document("invite-2") } returns memberDoc
        every { batch.set(countDoc, capture(countUpdate), SetOptions.merge()) } returns batch

        val result = dataSource.inviteMember(fundId, CircleMemberDto(userId = "invite-2", email = "member@example.com"))

        assertThat(result.isSuccess).isTrue()
        assertThat(countUpdate.captured["lastFundId"]).isEqualTo(fundId)
        assertThat(incremented).containsExactly(1L, 1L) // memberCount and the circle count
        verify(exactly = 1) { batch.commit() }
    }

    @Test
    fun getCircleCount_readsTheStoredNumber() = runTest {
        val snapshot: DocumentSnapshot = mockk {
            every { exists() } returns true
            every { getLong("count") } returns 3L
        }
        every { countDoc.get() } returns Tasks.forResult(snapshot)

        assertThat(dataSource.getCircleCount("Member@Example.com").getOrThrow()).isEqualTo(3)
    }

    @Test
    fun getCircleCount_withNoCounterYet_isZero() = runTest {
        val snapshot: DocumentSnapshot = mockk { every { exists() } returns false }
        every { countDoc.get() } returns Tasks.forResult(snapshot)

        assertThat(dataSource.getCircleCount("member@example.com").getOrThrow()).isEqualTo(0)
    }

    @Test
    fun rejoinMember_reactivatesTheirRecord_putsTheEmailBack_andMovesBothCounts() = runTest {
        val memberUpdate = slot<Map<String, Any>>()
        val fundUpdate = slot<Map<String, Any>>()
        every { batch.update(memberDoc, capture(memberUpdate)) } returns batch
        every { batch.update(fundDoc, capture(fundUpdate)) } returns batch
        every { batch.set(countDoc, any<Map<String, Any>>(), SetOptions.merge()) } returns batch
        every { FieldValue.arrayUnion(*anyVararg()) } returns mockk(name = "arrayUnion")

        val result = dataSource.rejoinMember(fundId, memberDocId, "member@example.com", "QA Member", "01700000001", emailInCircle = false)

        assertThat(result.isSuccess).isTrue()
        assertThat(memberUpdate.captured["status"]).isEqualTo("ACTIVE")
        assertThat(memberUpdate.captured["name"]).isEqualTo("QA Member")
        assertThat(memberUpdate.captured["phone"]).isEqualTo("01700000001")
        assertThat(fundUpdate.captured.keys).containsExactly("memberCount", "memberEmails", "hadOtherMembers", "updatedAt")
        assertThat(incremented).containsExactly(1L, 1L) // memberCount and the circle count
        verify(exactly = 1) { batch.set(countDoc, any<Map<String, Any>>(), SetOptions.merge()) }
        verify(exactly = 1) { batch.commit() }
    }

    @Test
    fun rejoinMember_whenTheEmailIsStillOnTheCircle_leavesItAndTheCircleCountAlone() = runTest {
        val fundUpdate = slot<Map<String, Any>>()
        every { batch.update(fundDoc, capture(fundUpdate)) } returns batch

        dataSource.rejoinMember(fundId, memberDocId, "member@example.com", "QA Member", "01700000001", emailInCircle = true)

        assertThat(fundUpdate.captured.keys).containsExactly("memberCount", "updatedAt")
        verify(exactly = 0) { batch.set(countDoc, any<Map<String, Any>>(), any<SetOptions>()) }
    }

    private suspend fun lateRefusal(): WriteKind? = withTimeoutOrNull(100) { rejections.rejected.first() }

    @Test
    fun leaveCircle_thatTheServerRefusesAfterTheWait_isReportedAsLeaving() = runTest {
        val commit = TaskCompletionSource<Void>()
        every { batch.commit() } returns commit.task

        dataSource.leaveCircle(fundId, memberDocId, "member@example.com", memberCountChange = -1)
        commit.setException(IllegalStateException("PERMISSION_DENIED"))

        assertThat(lateRefusal()).isEqualTo(WriteKind.LEAVE)
    }

    @Test
    fun inviteMember_marksTheCircleAsShared() = runTest {
        val fundUpdate = slot<Map<String, Any>>()
        every { membersCollection.document("invite-2") } returns memberDoc
        every { batch.update(fundDoc, capture(fundUpdate)) } returns batch

        dataSource.inviteMember(fundId, CircleMemberDto(userId = "invite-2", email = "member@example.com"))

        assertThat(fundUpdate.captured["hadOtherMembers"]).isEqualTo(true)
    }

    @Test
    fun rejoinMember_marksTheCircleAsShared() = runTest {
        val fundUpdate = slot<Map<String, Any>>()
        every { batch.update(fundDoc, capture(fundUpdate)) } returns batch

        dataSource.rejoinMember(fundId, memberDocId, "member@example.com", "QA Member", "01700000001", emailInCircle = false)

        assertThat(fundUpdate.captured["hadOtherMembers"]).isEqualTo(true)
    }
}

