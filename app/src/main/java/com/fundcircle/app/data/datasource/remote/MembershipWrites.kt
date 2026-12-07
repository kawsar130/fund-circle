package com.fundcircle.app.data.datasource.remote

import com.fundcircle.app.data.datasource.remote.FirestoreSchema.Fund
import com.fundcircle.app.data.datasource.remote.FirestoreSchema.Member
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.normalizedEmail
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.WriteBatch

/**
 * Batch contents for membership changes that two flows share: the everyday screens (queued
 * offline, see FirestoreWrites.awaitSyncOrQueue) and account deletion (awaited on the server).
 * Building them in one place keeps both flows in step with firestore.rules, which check exactly
 * these field sets. Callers create the batch and decide how to commit it.
 */
internal object MembershipWrites {

    /**
     * Hands the admin role from [currentAdminDocId] to [newAdminDocId]: the circle's admin fields
     * and both member records change in the same batch.
     */
    fun handOver(
        firestore: FirebaseFirestore,
        batch: WriteBatch,
        fundId: String,
        currentAdminDocId: String,
        newAdminDocId: String,
        newAdminEmail: String,
        now: Long
    ) {
        val fundRef = firestore.collection(FirestoreSchema.FUNDS).document(fundId)
        batch.update(fundRef, mapOf(Fund.ADMIN_ID to newAdminDocId, Fund.ADMIN_EMAIL to newAdminEmail, Fund.UPDATED_AT to now))
        batch.update(
            fundRef.collection(FirestoreSchema.MEMBERS).document(currentAdminDocId),
            mapOf(Member.ROLE to MemberRole.MEMBER.name, Member.UPDATED_AT to now)
        )
        batch.update(
            fundRef.collection(FirestoreSchema.MEMBERS).document(newAdminDocId),
            mapOf(Member.ROLE to MemberRole.ADMIN.name, Member.UPDATED_AT to now)
        )
    }

    /**
     * The member leaves: their record stays, marked LEFT (Invariant 4); their email comes off
     * `memberEmails`, which access, Your circles and the five-circle limit go by (Invariant 3);
     * memberCount moves by [memberCountChange]; and their circle count drops by one. Rules see
     * every write in a batch against the state before it, so the member still has access while
     * all of them are checked.
     */
    fun leave(
        firestore: FirebaseFirestore,
        batch: WriteBatch,
        fundId: String,
        memberDocId: String,
        email: String,
        memberCountChange: Int,
        now: Long
    ) {
        val fundRef = firestore.collection(FirestoreSchema.FUNDS).document(fundId)
        // memberEmails holds normalised emails; remove that form and the given one.
        val emails = listOf(email.normalizedEmail(), email.trim()).distinct()
        batch.update(
            fundRef.collection(FirestoreSchema.MEMBERS).document(memberDocId),
            mapOf(Member.STATUS to MemberStatus.LEFT.name, Member.LAST_ACTIVE_AT to now)
        )
        batch.update(
            fundRef,
            buildMap<String, Any> {
                put(Fund.MEMBER_EMAILS, FieldValue.arrayRemove(*emails.toTypedArray()))
                if (memberCountChange != 0) put(Fund.MEMBER_COUNT, FieldValue.increment(memberCountChange.toLong()))
                put(Fund.UPDATED_AT, now)
            }
        )
        CircleCounts.move(firestore, batch, email, fundId, change = -1)
    }
}
