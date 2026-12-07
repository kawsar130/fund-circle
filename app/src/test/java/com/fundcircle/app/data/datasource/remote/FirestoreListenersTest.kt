package com.fundcircle.app.data.datasource.remote

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.EventListener
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Test

/** The one way the data layer turns a snapshot listener into a Flow (FirestoreListeners.kt). */
class FirestoreListenersTest {

    private val registration: ListenerRegistration = mockk(relaxed = true)

    private fun doc(id: String): DocumentSnapshot = mockk { every { this@mockk.id } returns id }

    private fun snapshotOf(vararg ids: String): QuerySnapshot = mockk { every { documents } returns ids.map(::doc) }

    @Test
    fun observeList_emitsTheMappedDocuments_skippingNulls() = runTest {
        val query: Query = mockk()
        val listener = slot<EventListener<QuerySnapshot>>()
        every { query.addSnapshotListener(capture(listener)) } returns registration

        query.observeList { if (it.id == "skip") null else it.id.uppercase() }.test {
            listener.captured.onEvent(snapshotOf("a", "skip", "b"), null)
            assertThat(awaitItem()).containsExactly("A", "B").inOrder()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun observeList_closesWithTheListenerError() = runTest {
        val query: Query = mockk()
        val listener = slot<EventListener<QuerySnapshot>>()
        every { query.addSnapshotListener(capture(listener)) } returns registration
        val denied: FirebaseFirestoreException = mockk(relaxed = true)

        query.observeList { it.id }.test {
            listener.captured.onEvent(null, denied)
            assertThat(awaitError()).isSameInstanceAs(denied)
        }
    }

    @Test
    fun observeList_removesTheListenerWhenCollectionStops() = runTest {
        val query: Query = mockk()
        every { query.addSnapshotListener(any<EventListener<QuerySnapshot>>()) } returns registration

        query.observeList { it.id }.test { cancelAndIgnoreRemainingEvents() }

        verify { registration.remove() }
    }

    @Test
    fun observeList_withMetadataChanges_asksForThem() = runTest {
        // "Waiting to sync" needs the second event when an offline write reaches the server.
        val query: Query = mockk()
        every { query.addSnapshotListener(MetadataChanges.INCLUDE, any<EventListener<QuerySnapshot>>()) } returns registration

        query.observeList(MetadataChanges.INCLUDE) { it.id }.test { cancelAndIgnoreRemainingEvents() }

        verify { query.addSnapshotListener(MetadataChanges.INCLUDE, any<EventListener<QuerySnapshot>>()) }
    }

    @Test
    fun observeDocument_letsTheMapperDecideWhatAMissingDocumentMeans() = runTest {
        val ref: DocumentReference = mockk()
        val listener = slot<EventListener<DocumentSnapshot>>()
        every { ref.addSnapshotListener(capture(listener)) } returns registration
        val missing: DocumentSnapshot = mockk { every { exists() } returns false }
        val present: DocumentSnapshot = mockk { every { exists() } returns true; every { id } returns "m1" }

        ref.observeDocument { snapshot -> snapshot?.takeIf { it.exists() }?.id }.test {
            listener.captured.onEvent(missing, null)
            assertThat(awaitItem()).isNull()
            listener.captured.onEvent(present, null)
            assertThat(awaitItem()).isEqualTo("m1")
            cancelAndIgnoreRemainingEvents()
        }
        verify { registration.remove() }
    }
}
