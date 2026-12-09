package com.fundcircle.app.domain.model

/**
 * Who reversed an entry, when, and why (Invariant 4). Firestore keeps the older
 * field names on the entry (FirestoreSchema.Entry), which only the DTOs use.
 */
data class Reversal(
    val reason: String,
    val reversedAt: Long,
    val reversedBy: String
)
