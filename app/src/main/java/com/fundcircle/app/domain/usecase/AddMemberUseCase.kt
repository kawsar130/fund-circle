package com.fundcircle.app.domain.usecase

import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.normalizedEmail
import com.fundcircle.app.domain.repository.FundRepository
import com.fundcircle.app.domain.repository.MemberRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.util.Locale
import javax.inject.Inject

/**
 * Validates member inputs, auto-allocates next sequential Member ID (e.g. FC-005),
 * and dispatches atomic circle membership addition. Someone who left is added back on their
 * own record, keeping their member number and history.
 */
class AddMemberUseCase @Inject constructor(
    private val memberRepository: MemberRepository,
    private val fundRepository: FundRepository
) {
    suspend operator fun invoke(
        fundId: String,
        name: String,
        phone: String,
        email: String
    ): Result<Unit> {
        val trimmedName = name.trim()
        if (trimmedName.length !in 2..100) {
            return Result.failure(FundCircleError.Validation.MemberNameRequired())
        }

        val trimmedPhone = phone.trim()
        if (!trimmedPhone.all { it.isDigit() } || trimmedPhone.length != 11) {
            return Result.failure(FundCircleError.Validation.InvalidPhone())
        }

        val trimmedEmail = email.normalizedEmail()
        val emailRegex = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        if (!emailRegex.matches(trimmedEmail)) {
            return Result.failure(FundCircleError.Validation.InvalidEmail())
        }

        // Fail closed: a circle always has its creator's record, so a failed or empty read means the
        // list isn't loaded (offline, nothing cached). Guessing would skip the duplicate check and
        // hand out FC-001 again.
        val existingMembers = readOrFail { memberRepository.observeMembers(fundId).first() }
            .getOrElse { return Result.failure(it) }
            .ifEmpty { return Result.failure(FundCircleError.Network.OfflineNoCache) }

        val existing = existingMembers.firstOrNull { it.email.equals(trimmedEmail, ignoreCase = true) }
        if (existing != null && existing.status != MemberStatus.LEFT) {
            return Result.failure(
                FundCircleError.Conflict.DuplicateEntry(
                    "Member with email $trimmedEmail already exists in this circle."
                )
            )
        }

        // Someone marked as left by an admin before the fix kept their email on the circle, so that
        // circle already counts toward their five and adding them back changes nothing there.
        val emailInCircle = existing != null &&
            readOrFail { fundRepository.observeCircle(fundId).first().memberEmails }
                .getOrElse { return Result.failure(it) }
                .any { it.equals(trimmedEmail, ignoreCase = true) }

        // Five-circle limit. If the count cannot be read (offline), the security rules still refuse
        // a sixth circle when the write reaches the server.
        if (!emailInCircle) {
            val circleCount = memberRepository.getCircleCount(trimmedEmail).getOrNull()
            if (circleCount != null && circleCount >= MAX_CIRCLES) {
                return Result.failure(FundCircleError.Business.MemberCircleLimitReached)
            }
        }

        if (existing != null) {
            return memberRepository.rejoinMember(
                fundId = fundId,
                memberDocId = existing.memberDocId,
                email = trimmedEmail,
                name = trimmedName,
                phone = trimmedPhone,
                emailInCircle = emailInCircle
            )
        }

        val nextMemberCode = computeNextMemberCode(existingMembers)

        return memberRepository.inviteMember(
            fundId = fundId,
            name = trimmedName,
            phone = trimmedPhone,
            email = trimmedEmail,
            memberCode = nextMemberCode
        )
    }

    /** Runs a read; a domain error passes through, anything else means the data isn't available. */
    private suspend fun <T> readOrFail(read: suspend () -> T): Result<T> = try {
        Result.success(read())
    } catch (e: CancellationException) {
        throw e
    } catch (e: FundCircleError) {
        Result.failure(e)
    } catch (_: Exception) {
        Result.failure(FundCircleError.Network.OfflineNoCache)
    }

    companion object {
        /** A person can be in at most this many circles; the security rules enforce the same number. */
        const val MAX_CIRCLES = 5

        fun computeNextMemberCode(existingMembers: List<CircleMember>): String {
            val maxIndex = existingMembers.mapNotNull { member ->
                val id = member.memberCode.trim()
                if (id.startsWith("FC-", ignoreCase = true)) {
                    id.substringAfter("FC-").toIntOrNull()
                } else null
            }.maxOrNull() ?: existingMembers.size

            val nextIndex = maxOf(1, maxIndex + 1)
            return String.format(Locale.US, "FC-%03d", nextIndex)
        }
    }
}
