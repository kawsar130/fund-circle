package com.fundcircle.app.data.datasource.remote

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
import io.mockk.unmockkStatic
import io.mockk.verify
import org.junit.After
import org.junit.Before
import org.junit.Test

/**
 * The batch contents that leaving, handing over and account deletion share. firestore.rules check
 * exactly these field sets, so each test pins one write's fields.
 */
class MembershipWritesTest {

    private val firestore: FirebaseFirestore = mockk(relaxed = true)
    private val batch: WriteBatch = mockk(relaxed = true)
    private val funds: CollectionReference = mockk(relaxed = true)
    private val fundDoc: DocumentReference = mockk(relaxed = true)
    private val members: CollectionReference = mockk(relaxed = true)
    private val adminDoc: DocumentReference = mockk(relaxed = true)
    private val memberDoc: DocumentReference = mockk(relaxed = true)
    private val counts: CollectionReference = mockk(relaxed = true)
    private val countDoc: DocumentReference = mockk(relaxed = true)

    private val updates = mutableMapOf<DocumentReference, Map<String, Any>>()
    private val arrayRemoved = mutableListOf<Any?>()
    private val incremented = mutableListOf<Long>()

    @Before
    fun setUp() {
        mockkStatic(FieldValue::class)
        every { FieldValue.arrayRemove(*anyVararg()) } answers {
            @Suppress("UNCHECKED_CAST")
            arrayRemoved.addAll(args[0] as Array<Any?>)
            ARRAY_REMOVE
        }
        every { FieldValue.increment(any<Long>()) } answers {
            incremented += firstArg<Long>()
            INCREMENT
        }
        every { firestore.collection(FirestoreSchema.FUNDS) } returns funds
        every { funds.document(FUND) } returns fundDoc
        every { fundDoc.collection(FirestoreSchema.MEMBERS) } returns members
        every { members.document(ADMIN) } returns adminDoc
        every { members.document(MEMBER) } returns memberDoc
        every { firestore.collection(FirestoreSchema.CIRCLE_COUNTS) } returns counts
        every { counts.document("member@example.com") } returns countDoc
        every { batch.update(any<DocumentReference>(), any<Map<String, Any>>()) } answers {
            updates[firstArg()] = secondArg()
            batch
        }
    }

    @After
    fun tearDown() {
        unmockkStatic(FieldValue::class)
    }

    @Test
    fun handOver_movesTheAdminFieldsAndBothRoles_inOneBatch() {
        MembershipWrites.handOver(firestore, batch, FUND, ADMIN, MEMBER, "member@example.com", now = 42L)

        assertThat(updates[fundDoc]).containsExactly(
            FirestoreSchema.Fund.ADMIN_ID, MEMBER,
            FirestoreSchema.Fund.ADMIN_EMAIL, "member@example.com",
            FirestoreSchema.Fund.UPDATED_AT, 42L,
        )
        assertThat(updates[adminDoc]).containsExactly(
            FirestoreSchema.Member.ROLE, "MEMBER", FirestoreSchema.Member.UPDATED_AT, 42L,
        )
        assertThat(updates[memberDoc]).containsExactly(
            FirestoreSchema.Member.ROLE, "ADMIN", FirestoreSchema.Member.UPDATED_AT, 42L,
        )
    }

    @Test
    fun leave_marksTheRecordLeft_neverDeletesIt() {
        MembershipWrites.leave(firestore, batch, FUND, MEMBER, "member@example.com", memberCountChange = -1, now = 42L)

        assertThat(updates[memberDoc]).containsExactly(
            FirestoreSchema.Member.STATUS, "LEFT", FirestoreSchema.Member.LAST_ACTIVE_AT, 42L,
        )
        verify(exactly = 0) { batch.delete(any()) }
    }

    @Test
    fun leave_takesTheEmailOffTheCircle_movesTheCountAndTheirCircleCount() {
        MembershipWrites.leave(firestore, batch, FUND, MEMBER, "member@example.com", memberCountChange = -1, now = 42L)

        assertThat(updates[fundDoc]).containsExactly(
            FirestoreSchema.Fund.MEMBER_EMAILS, ARRAY_REMOVE,
            FirestoreSchema.Fund.MEMBER_COUNT, INCREMENT,
            FirestoreSchema.Fund.UPDATED_AT, 42L,
        )
        assertThat(arrayRemoved).containsExactly("member@example.com")
        // memberCount −1, then the email's circle count −1 (CircleCounts).
        assertThat(incremented).containsExactly(-1L, -1L).inOrder()
        verify {
            batch.set(
                countDoc,
                mapOf(FirestoreSchema.CircleCount.COUNT to INCREMENT, FirestoreSchema.CircleCount.LAST_FUND_ID to FUND),
                any<SetOptions>(),
            )
        }
    }

    @Test
    fun leave_removesBothTheNormalisedAndTheGivenSpellingOfTheEmail() {
        MembershipWrites.leave(firestore, batch, FUND, MEMBER, " Member@Example.com ", memberCountChange = -1, now = 42L)

        assertThat(arrayRemoved).containsExactly("member@example.com", "Member@Example.com")
    }

    @Test
    fun leave_withNoCountChange_leavesMemberCountAlone() {
        // A member who was already inactive is no longer counted.
        MembershipWrites.leave(firestore, batch, FUND, MEMBER, "member@example.com", memberCountChange = 0, now = 42L)

        assertThat(updates[fundDoc]).doesNotContainKey(FirestoreSchema.Fund.MEMBER_COUNT)
        assertThat(incremented).containsExactly(-1L) // the circle count only
    }

    @Test
    fun circleCount_isKeyedByTheNormalisedEmail() {
        val ref = CircleCounts.ref(firestore, "  Member@Example.COM")

        assertThat(ref).isSameInstanceAs(countDoc)
    }

    private companion object {
        const val FUND = "fund-1"
        const val ADMIN = "admin-uid"
        const val MEMBER = "member-1"
        val ARRAY_REMOVE: FieldValue = mockk(name = "arrayRemove")
        val INCREMENT: FieldValue = mockk(name = "increment")
    }
}
