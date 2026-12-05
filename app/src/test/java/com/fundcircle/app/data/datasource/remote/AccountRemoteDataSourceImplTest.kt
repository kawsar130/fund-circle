package com.fundcircle.app.data.datasource.remote

import com.fundcircle.app.domain.repository.MemberRecordRef
import com.google.android.gms.tasks.Tasks
import com.google.common.truth.Truth.assertThat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QueryDocumentSnapshot
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Test

class AccountRemoteDataSourceImplTest {

    private val firestore: FirebaseFirestore = mockk(relaxed = true)
    private val auth: FirebaseAuth = mockk(relaxed = true)
    private val dataSource = AccountRemoteDataSourceImpl(firestore, auth)

    @Test
    fun deleteSignInAccount_withNoUser_succeeds() = runTest {
        every { auth.currentUser } returns null

        dataSource.deleteSignInAccount() // Already gone: nothing to delete, and no error.
    }

    @Test
    fun findMyMemberRecords_lowercasesTheEmail_andKeepsOnlyCircleMembers() = runTest {
        val group: Query = mockk()
        val byEmail: Query = mockk()
        every { firestore.collectionGroup("members") } returns group
        every { group.whereEqualTo("email", "me@x.com") } returns byEmail
        val inCircle = memberDoc(id = "invite-7", parentCollection = "funds", fundId = "f1")
        val elsewhere = memberDoc(id = "x", parentCollection = "users", fundId = "u1")
        val snapshot: QuerySnapshot = mockk { every { documents } returns listOf(inCircle, elsewhere) }
        every { byEmail.get(Source.SERVER) } returns Tasks.forResult(snapshot)

        val records = dataSource.findMyMemberRecords("  Me@X.com ")

        assertThat(records).containsExactly(MemberRecordRef(fundId = "f1", memberDocId = "invite-7"))
    }

    @Test
    fun deleteCircleCount_withNoCount_writesNothing() = runTest {
        val counts: CollectionReference = mockk()
        val countDoc: DocumentReference = mockk(relaxed = true)
        val missing: DocumentSnapshot = mockk { every { exists() } returns false }
        every { firestore.collection("circle_counts") } returns counts
        every { counts.document("me@x.com") } returns countDoc
        every { countDoc.get(Source.SERVER) } returns Tasks.forResult(missing)

        dataSource.deleteCircleCount("me@x.com")

        verify(exactly = 0) { countDoc.delete() }
    }

    private fun memberDoc(id: String, parentCollection: String, fundId: String): QueryDocumentSnapshot {
        val top: CollectionReference = mockk { every { this@mockk.id } returns parentCollection }
        val owner: DocumentReference = mockk {
            every { this@mockk.id } returns fundId
            every { parent } returns top
        }
        val members: CollectionReference = mockk { every { parent } returns owner }
        val ref: DocumentReference = mockk { every { parent } returns members }
        return mockk {
            every { this@mockk.id } returns id
            every { reference } returns ref
        }
    }
}
