package com.fundcircle.app.data.datasource.remote

import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.WriteBatch
import java.util.Locale

/**
 * The five-circle limit. `/circle_counts/{email}` holds how many circles an email belongs to
 * (how many funds list it in memberEmails). It is keyed by email because people are added by
 * email before they ever sign in. The security rules let it move only by one, in the same batch
 * that adds the email to a circle or takes it off one, and never past five.
 */
internal object CircleCounts {
    private const val COLLECTION = "circle_counts"
    const val FIELD_COUNT = "count"
    private const val FIELD_LAST_FUND_ID = "lastFundId"

    fun ref(firestore: FirebaseFirestore, email: String): DocumentReference =
        firestore.collection(COLLECTION).document(email.trim().lowercase(Locale.ROOT))

    /** Moves [email]'s count by [change] in [batch], naming [fundId] as the circle that moved it. */
    fun move(firestore: FirebaseFirestore, batch: WriteBatch, email: String, fundId: String, change: Long) {
        batch.set(
            ref(firestore, email),
            mapOf(
                FIELD_COUNT to FieldValue.increment(change),
                FIELD_LAST_FUND_ID to fundId
            ),
            SetOptions.merge()
        )
    }
}
