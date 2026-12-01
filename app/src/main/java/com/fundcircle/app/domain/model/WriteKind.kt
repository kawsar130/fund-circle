package com.fundcircle.app.domain.model

/**
 * What a write changes, so a write the server refuses after the app has already reported it
 * as saved can be named to the user (Invariant 5).
 */
enum class WriteKind {
    DEPOSIT,
    EXPENSE,
    REVERSAL,
    NEW_CIRCLE,
    LOCK,
    ADMIN_TRANSFER,
    MY_DETAILS,
    NEW_MEMBER,
    MEMBER_STATUS,
    LEAVE
}
