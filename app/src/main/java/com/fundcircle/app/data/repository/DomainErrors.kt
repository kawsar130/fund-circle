package com.fundcircle.app.data.repository

import com.fundcircle.app.domain.model.FundCircleError
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException

/**
 * The one mapping from Firebase failures to [FundCircleError], used by every repository so the
 * same Firestore error means the same thing on every screen (API spec § 7). Domain errors and
 * cancellation pass through unchanged; anything unrecognised is returned as it is, and the
 * presentation layer shows its own fallback words for it (never its message).
 */
internal fun Throwable.toDomainError(): Throwable = when (this) {
    is CancellationException -> this
    is FundCircleError -> this
    is FirebaseNetworkException -> FundCircleError.Network.Timeout
    is FirebaseFirestoreException -> when (code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> FundCircleError.Authorization.NotAuthorized
        FirebaseFirestoreException.Code.NOT_FOUND -> FundCircleError.NotFound.ResourceNotFound
        FirebaseFirestoreException.Code.ALREADY_EXISTS -> FundCircleError.Conflict.DuplicateEntry()
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> FundCircleError.Network.Timeout
        // FAILED_PRECONDITION usually means a missing index, not a locked currency.
        else -> FundCircleError.Unexpected(code.name)
    }
    else -> this
}
