package com.fundcircle.app.data.datasource.remote

import com.fundcircle.app.domain.model.normalizedEmail
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.WriteBatch

/**
 * The five-circle limit. `/circle_counts/{email}` holds how many circles an email belongs to
 * (how many funds list it in memberEmails). It is keyed by email because people are added by
 * email before they ever sign in. The security rules let it move only by one, in the same batch
 * that adds the email to a circle or takes it off one, and never past five.
 */
internal object CircleCounts {
    fun ref(firestore: FirebaseFirestore, email: String): DocumentReference =
        firestore.collection(FirestoreSchema.CIRCLE_COUNTS).document(email.normalizedEmail())

    /** Moves [email]'s count by [change] in [batch], naming [fundId] as the circle that moved it. */
    fun move(firestore: FirebaseFirestore, batch: WriteBatch, email: String, fundId: String, change: Long) {
        batch.set(
            ref(firestore, email),
            mapOf(
                FirestoreSchema.CircleCount.COUNT to FieldValue.increment(change),
                FirestoreSchema.CircleCount.LAST_FUND_ID to fundId
            ),
            SetOptions.merge()
        )
    }
}
