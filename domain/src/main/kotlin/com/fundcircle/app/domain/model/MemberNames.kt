package com.fundcircle.app.domain.model

/**
 * How a stored member name reads on screen. Deposits saved before PR 4 store the name with the
 * member number appended ("Kawsar Ahmed (FC-001)"); the number is dropped for display. Exports keep
 * what is stored.
 */
object MemberNames {
    private val memberNumberSuffix = Regex("""\s*\([A-Z]{2,}-\d+\)$""")

    fun display(stored: String): String = stored.trim().replace(memberNumberSuffix, "").trim()
}
