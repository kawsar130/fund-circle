package com.fundcircle.app.core.security

/**
 * Utility for masking sensitive PII fields like NID numbers.
 * Masking rule for the KYC NID (API Specification § 3.3):
 * Masks the NID resulting in `•••• •••• 9821`.
 */
object PrivacyMaskUtils {
    fun maskNid(nidNumber: String): String {
        val trimmed = nidNumber.trim()
        return if (trimmed.length >= 4) {
            "•••• •••• " + trimmed.takeLast(4)
        } else {
            "•••• •••• ••••"
        }
    }
}
