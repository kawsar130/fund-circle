package com.fundcircle.app.presentation.screens.members.detail

import androidx.annotation.StringRes
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.MemberKyc
import com.fundcircle.app.domain.model.MemberNames
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.toTransactionItem
import com.fundcircle.app.presentation.common.EntryRowContent
import com.fundcircle.app.presentation.common.extractInitials
import com.fundcircle.app.presentation.common.toEntryRowContent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** What the admin can do to another member, and the status each one sets (spec 6.9). */
enum class MemberAction(val target: MemberStatus) {
    DEACTIVATE(MemberStatus.INACTIVE),
    MARK_LEFT(MemberStatus.LEFT),
    REACTIVATE(MemberStatus.ACTIVE)
}

/** One row of the admin's Details panel. A null value reads "Not provided yet". */
data class MemberDetailFact(@StringRes val label: Int, val value: UiText?)

/** One of the member's deposits, with its ID so a tap opens Entry. */
data class MemberDeposit(val id: String, val row: EntryRowContent)

/** Everything the Member screen shows (spec 6.9). */
data class MemberPageContent(
    val name: String,
    val initials: String,
    val isSelf: Boolean,
    val subtitle: UiText,
    val paidIn: Long,
    val depositCount: Long,
    val deposits: List<MemberDeposit>,
    val details: List<MemberDetailFact>?,
    /** The details failed to load: the panel offers Try again instead of reading "Not provided yet". */
    val detailsFailed: Boolean = false,
    val actions: List<MemberAction>
)

object MemberPage {

    fun build(
        member: CircleMember,
        circle: FundCircle,
        deposits: List<Deposit>,
        kyc: MemberKyc?,
        isNidRevealed: Boolean,
        isAdmin: Boolean,
        isSelf: Boolean,
        selfEmail: String?,
        now: Long,
        zone: TimeZone,
        locale: Locale,
        kycFailed: Boolean = false
    ): MemberPageContent {
        val name = MemberNames.display(member.name).ifBlank { member.email }
        val isCircleAdmin = member.role == MemberRole.ADMIN || member.memberDocId == circle.adminId
        return MemberPageContent(
            name = name,
            initials = extractInitials(name),
            isSelf = isSelf,
            subtitle = subtitle(member, isCircleAdmin, zone, locale),
            paidIn = member.totalContributed,
            depositCount = member.depositCount,
            deposits = deposits.map { deposit ->
                MemberDeposit(deposit.id, deposit.toTransactionItem().toEntryRowContent(circle.currency, selfEmail, now, zone, locale))
            },
            // Your own page links to My details instead; the panel is for the admin looking at others.
            details = if (isAdmin && !isSelf) details(member, kyc, isNidRevealed) else null,
            detailsFailed = isAdmin && !isSelf && kycFailed,
            actions = if (isAdmin && !isSelf && member.memberDocId != circle.adminId && !circle.isLocked) actionsFor(member.status) else emptyList()
        )
    }

    private fun subtitle(member: CircleMember, isCircleAdmin: Boolean, zone: TimeZone, locale: Locale): UiText {
        if (member.status == MemberStatus.PENDING) return UiText.StringResource(R.string.common_invited)
        val joined = SimpleDateFormat("d MMM yyyy", locale).apply { timeZone = zone }.format(Date(member.joinedAt))
        val line = when {
            member.status == MemberStatus.INACTIVE -> R.string.member_joined_deactivated
            member.status == MemberStatus.LEFT -> R.string.member_joined_left
            isCircleAdmin -> R.string.member_joined_admin
            else -> R.string.member_joined
        }
        return UiText.StringResource(line, joined)
    }

    private fun details(member: CircleMember, kyc: MemberKyc?, isNidRevealed: Boolean): List<MemberDetailFact> {
        fun text(value: String?): UiText? = value?.trim()?.takeIf { it.isNotEmpty() }?.let { UiText.DynamicString(it) }
        // A mask over nothing would hide that no ID was given: with no number there is nothing to show.
        val nid = kyc?.nidNumber?.takeIf { it.isNotBlank() }?.let { number -> if (isNidRevealed) number else kyc.maskedNid }
        return listOf(
            MemberDetailFact(R.string.member_fact_number, text(member.memberCode)),
            MemberDetailFact(R.string.member_fact_phone, text(member.phone)),
            MemberDetailFact(R.string.member_fact_nid, text(nid)),
            MemberDetailFact(R.string.member_fact_nominee, text(kyc?.nomineeName)),
            MemberDetailFact(R.string.member_fact_relationship, text(kyc?.nomineeRelation)),
            MemberDetailFact(R.string.member_fact_nominee_phone, text(kyc?.nomineePhone))
        )
    }

    /** Today's rules: active members can be deactivated or marked as left; anyone else can be reactivated. */
    private fun actionsFor(status: MemberStatus): List<MemberAction> = when (status) {
        MemberStatus.ACTIVE -> listOf(MemberAction.DEACTIVATE, MemberAction.MARK_LEFT)
        MemberStatus.INACTIVE -> listOf(MemberAction.REACTIVATE, MemberAction.MARK_LEFT)
        MemberStatus.LEFT, MemberStatus.PENDING -> listOf(MemberAction.REACTIVATE)
    }
}
