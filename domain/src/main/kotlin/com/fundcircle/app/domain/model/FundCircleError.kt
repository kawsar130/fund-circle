package com.fundcircle.app.domain.model

/**
 * Exhaustive domain error taxonomy as specified in API Specification § 7.
 * Maps deterministic error scenarios across Validation, Authorization, Conflict, Business, NotFound, and Network.
 */
sealed class FundCircleError(override val message: String) : Exception(message) {

    sealed class Validation(override val message: String) : FundCircleError(message) {
        data class InvalidAmount(val actual: Long) : Validation("Amount must be a whole positive integer >= 1.")
        data class FutureDateNotAllowed(val timestamp: Long) : Validation("Transaction date cannot be in the future.")
        data class InvalidName(val length: Int) : Validation("Circle name must be between 3 and 50 characters.")
        data class DescriptionTooShort(val length: Int) : Validation("Description must be between 3 and 250 characters.")
        data class DescriptionTooLong(val length: Int) : Validation("Description cannot exceed 250 characters.")
        data object MemberRequired : Validation("Contributing member must be selected.")
        data class ReversalReasonRequired(val length: Int) : Validation("A reversal reason of at least 5 characters is required.")
        data class InvalidNid(val detail: String = "NID must be 10, 13, or 17 numeric digits.") : Validation(detail)
        data class InvalidPhone(val detail: String = "Phone number must be a valid 11-digit mobile number.") : Validation(detail)
        data class InvalidEmail(val detail: String = "Please enter a valid email address.") : Validation(detail)
        data class InvalidNomineeName(val length: Int) : Validation("Nominee name must be between 3 and 100 characters.")
        data class InvalidNomineeRelation(val detail: String = "Nominee relationship is required.") : Validation(detail)
        data class MemberNameRequired(val detail: String = "Full name must be between 2 and 100 characters.") : Validation(detail)
    }

    sealed class Authorization(override val message: String) : FundCircleError(message) {
        data object NotCircleMember : Authorization("You are not an active member of this circle.")
        data object AdminPrivilegeRequired : Authorization("This operation requires Circle Administrator privileges.")
        data object SessionExpired : Authorization("Your session has expired. Please sign in again.")
        data class AuthenticationFailed(val detail: String = "Authentication failed. Please try again.") : Authorization(detail)
        data object NotAuthorized : Authorization("You do not have administrative permission for this action.")
        /** Firebase deletes an account only after a recent sign-in; sign in again and retry. */
        data object RecentSignInRequired : Authorization("Please sign in again to delete your account.")
        /** Signed in again with a different Google account than the one being deleted. */
        data object WrongAccount : Authorization("Choose the Google account you signed in with.")
    }

    sealed class Conflict(override val message: String) : FundCircleError(message) {
        data class EntryAlreadyReversed(val txId: String) : Conflict("Entry $txId has already been reversed.")
        data object CurrencyLocked : Conflict("Base currency is permanently locked once transactions exist.")
        data class DuplicateEntry(val detail: String = "A circle or entry with this ID already exists.") : Conflict(detail)
    }

    sealed class Business(override val message: String) : FundCircleError(message) {
        data object CircleLimitReached : Business("You have reached the maximum limit of ${CircleLimits.MAX_CIRCLES} circles.")
        data object MemberCircleLimitReached : Business("This person is already in ${CircleLimits.MAX_CIRCLES} circles.")
        data object AdminMustHandOver : Business("The admin must hand the circle to another member before leaving.")
        data object CannotTransferToSelf : Business("The admin role must go to another member.")
        data object CannotDeleteActiveFund : Business("Circles with recorded deposits or expenses cannot be deleted.")
        data object CircleLocked : Business("This circle is locked. New transactions and reversals are paused.")
        data object UnsyncedChanges : Business("Some changes on this phone have not synced yet.")
    }

    sealed class NotFound(override val message: String) : FundCircleError(message) {
        data object ResourceNotFound : NotFound("The requested circle or transaction could not be found.")
    }

    sealed class Network(override val message: String) : FundCircleError(message) {
        data object OfflineNoCache : Network("Device is offline and requested data is not cached.")
        data object Timeout : Network("The operation timed out. Please check your network connection.")
        data object Offline : Network("Device is offline.")
    }

    /** A backend failure with no specific domain meaning (for example a missing index). */
    data class Unexpected(val code: String) : FundCircleError("Something went wrong ($code). Please try again.")
}
