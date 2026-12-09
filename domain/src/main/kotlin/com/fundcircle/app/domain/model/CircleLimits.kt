package com.fundcircle.app.domain.model

/** Limits the app checks before writing; firestore.rules enforce the same numbers on the server. */
object CircleLimits {
    /** A person can be in at most this many circles (`circle_counts`). */
    const val MAX_CIRCLES = 5
}
