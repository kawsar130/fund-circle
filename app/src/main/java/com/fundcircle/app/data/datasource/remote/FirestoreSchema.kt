package com.fundcircle.app.data.datasource.remote

/**
 * Every Firestore collection and field name the app writes or queries by, in one place.
 *
 * Mirrors the wire contract (docs/Fund_Circle_API_Specification_v1.0.md § 3) and the field lists
 * in firestore.rules. A new field goes here, in its DTO, in the rules' allowed keys and in the
 * spec, in the same change (AGENTS.md § 6, "Add a Firestore field"). Data sources use these
 * names instead of string literals; ArchitectureTest checks that.
 */
internal object FirestoreSchema {

    // Collections and fixed document IDs.
    const val FUNDS = "funds"
    const val MEMBERS = "members"
    const val KYC = "kyc"
    const val KYC_IDENTITY = "identity"
    const val DEPOSITS = "deposits"
    const val EXPENSES = "expenses"
    const val AUDIT_LOGS = "audit_logs"
    const val USERS = "users"
    const val INVITATIONS = "invitations"
    const val CIRCLE_COUNTS = "circle_counts"

    /** `/funds/{fundId}`: the circle and its stored totals. */
    object Fund {
        const val ADMIN_ID = "adminId"
        const val ADMIN_EMAIL = "adminEmail"
        const val MEMBER_EMAILS = "memberEmails"
        const val MEMBER_COUNT = "memberCount"
        const val HAD_OTHER_MEMBERS = "hadOtherMembers"
        const val IS_LOCKED = "isLocked"
        const val TOTAL_DEPOSITS = "totalDeposits"
        const val TOTAL_EXPENSES = "totalExpenses"
        const val RECORDED_BALANCE = "recordedBalance"
        /** The entry a totals change belongs to; the rules pair the two. */
        const val LAST_TX_ID = "lastTxId"
        const val UPDATED_AT = "updatedAt"
    }

    /** `/funds/{fundId}/members/{memberDocId}`. */
    object Member {
        /** The display code ("FC-001"), not the document ID; see the glossary in AGENTS.md. */
        const val MEMBER_ID = "memberId"
        const val EMAIL = "email"
        const val NAME = "name"
        const val PHONE = "phone"
        const val ROLE = "role"
        const val STATUS = "status"
        const val TOTAL_CONTRIBUTED = "totalContributed"
        const val DEPOSIT_COUNT = "depositCount"
        const val LAST_ACTIVE_AT = "lastActiveAt"
        const val UPDATED_AT = "updatedAt"
    }

    /** `.../members/{memberDocId}/kyc/identity` ("My details"). */
    object Kyc {
        const val NID_NUMBER = "nidNumber"
        const val NOMINEE_NAME = "nomineeName"
        const val NOMINEE_PHONE = "nomineePhone"
        const val NOMINEE_RELATION = "nomineeRelation"
        const val VERIFIED_BY_ADMIN = "verifiedByAdmin"
        const val UPDATED_AT = "updatedAt"
    }

    /** `/funds/{fundId}/deposits/{id}` and `/expenses/{id}`. */
    object Entry {
        const val AMOUNT = "amount"
        const val DEPOSIT_DATE = "depositDate"
        const val EXPENSE_DATE = "expenseDate"
        /** On a deposit: the contributor's member document ID. */
        const val MEMBER_ID = "memberId"
        const val CREATED_AT = "createdAt"
        const val IS_VOID = "isVoid"
        const val VOID_REASON = "voidReason"
        const val VOIDED_BY = "voidedBy"
        const val VOIDED_AT = "voidedAt"
    }

    /** `/users/{uid}`. */
    object User {
        const val USER_ID = "userId"
        const val EMAIL = "email"
        const val DISPLAY_NAME = "displayName"
        const val PHOTO_URL = "photoUrl"
        const val CREATED_CIRCLE_COUNT = "createdCircleCount"
        const val CREATED_AT = "createdAt"
        const val LAST_ACTIVE_AT = "lastActiveAt"
    }

    /** `/circle_counts/{email}`: how many circles an email is in (at most five). */
    object CircleCount {
        const val COUNT = "count"
        const val LAST_FUND_ID = "lastFundId"
    }
}
