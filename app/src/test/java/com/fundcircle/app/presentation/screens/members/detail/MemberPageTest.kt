package com.fundcircle.app.presentation.screens.members.detail

import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.MemberKyc
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.testutil.aCircle
import com.fundcircle.app.testutil.aDeposit
import com.fundcircle.app.testutil.aKyc
import com.fundcircle.app.testutil.aMember
import com.google.common.truth.Truth.assertThat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Test

class MemberPageTest {

    private val zone = TimeZone.getTimeZone("Asia/Dhaka")
    private val locale = Locale.UK
    private fun at(month: Int, day: Int): Long =
        Calendar.getInstance(zone).apply { clear(); set(2026, month - 1, day, 12, 0) }.timeInMillis
    private val now = at(11, 30)

    private val circle = aCircle(
        id = "f1", name = "Test", description = null, currency = Currency.BDT, adminId = "admin", adminEmail = "admin@x.com",
        memberEmails = emptyList(), memberCount = 2, totalDeposits = 0L, totalExpenses = 0L, recordedBalance = 0L,
        isLocked = false, createdAt = 1L
    )

    private val nasrin = aMember(
        memberDocId = "u2", memberCode = "FC-002", email = "na@x.com", name = "Nasrin Akter (FC-002)", phone = "01711111111",
        role = MemberRole.MEMBER, status = MemberStatus.ACTIVE, totalContributed = 25_000L, depositCount = 3L,
        joinedAt = at(11, 21), lastActiveAt = 1L
    )

    private val kyc = aKyc(
        memberDocId = "u2", nidNumber = "1234567890", maskedNid = "******7890", nomineeName = "Rahim Uddin",
        nomineePhone = "", nomineeRelation = "Brother"
    )

    private val deposit = aDeposit(
        id = "d1", fundId = "f1", memberDocId = "u2", memberEmail = "na@x.com", memberName = "Nasrin Akter",
        amount = 10_000L, depositDate = at(11, 24), paymentMethod = PaymentMethod.CASH, note = null
    )

    private fun build(
        member: CircleMember = nasrin,
        circle: FundCircle = this.circle,
        deposits: List<Deposit> = listOf(deposit),
        kyc: MemberKyc? = this.kyc,
        revealed: Boolean = false,
        isAdmin: Boolean = true,
        isSelf: Boolean = false
    ) = MemberPage.build(member, circle, deposits, kyc, revealed, isAdmin, isSelf, if (isSelf) member.email else "admin@x.com", now, zone, locale)

    @Test
    fun actions_active_deactivateAndMarkLeft() {
        assertThat(build().actions).containsExactly(MemberAction.DEACTIVATE, MemberAction.MARK_LEFT).inOrder()
    }

    @Test
    fun actions_inactive_reactivateAndMarkLeft() {
        assertThat(build(member = nasrin.copy(status = MemberStatus.INACTIVE)).actions)
            .containsExactly(MemberAction.REACTIVATE, MemberAction.MARK_LEFT).inOrder()
    }

    @Test
    fun actions_left_reactivateOnly() {
        assertThat(build(member = nasrin.copy(status = MemberStatus.LEFT)).actions).containsExactly(MemberAction.REACTIVATE)
        assertThat(build(member = nasrin.copy(status = MemberStatus.PENDING)).actions).containsExactly(MemberAction.REACTIVATE)
    }

    @Test
    fun actions_noneForSelf() {
        assertThat(build(isSelf = true).actions).isEmpty()
    }

    @Test
    fun actions_noneForCircleAdmin() {
        assertThat(build(member = nasrin.copy(memberDocId = "admin")).actions).isEmpty()
    }

    @Test
    fun actions_noneWhenLocked() {
        assertThat(build(circle = circle.copy(isLocked = true)).actions).isEmpty()
    }

    @Test
    fun actions_noneForMembers() {
        assertThat(build(isAdmin = false).actions).isEmpty()
    }

    @Test
    fun header_nameWithoutMemberNumber() {
        val page = build()
        assertThat(page.name).isEqualTo("Nasrin Akter")
        assertThat(page.initials).isEqualTo("NA")
        assertThat(page.paidIn).isEqualTo(25_000L)
        assertThat(page.depositCount).isEqualTo(3L)
    }

    @Test
    fun subtitle_joined() {
        assertThat(build().subtitle).isEqualTo(UiText.StringResource(R.string.member_joined, "21 Nov 2026"))
    }

    @Test
    fun subtitle_joinedWithAdmin() {
        val admin = nasrin.copy(role = MemberRole.ADMIN)
        assertThat(build(member = admin).subtitle).isEqualTo(UiText.StringResource(R.string.member_joined_admin, "21 Nov 2026"))
    }

    @Test
    fun subtitle_pending_isInvited() {
        assertThat(build(member = nasrin.copy(status = MemberStatus.PENDING)).subtitle)
            .isEqualTo(UiText.StringResource(R.string.common_invited))
    }

    @Test
    fun details_nullForMembers_listedForAdmin() {
        assertThat(build(isAdmin = false, isSelf = true).details).isNull()
        assertThat(build().details!!.map { it.label }).containsExactly(
            R.string.member_fact_number, R.string.member_fact_phone, R.string.member_fact_nid, R.string.member_fact_nominee,
            R.string.member_fact_relationship, R.string.member_fact_nominee_phone
        ).inOrder()
    }

    @Test
    fun admin_seesTheMembersNumberFirst() {
        val number = build().details!!.first()

        assertThat(number.label).isEqualTo(R.string.member_fact_number)
        assertThat(number.value).isEqualTo(UiText.DynamicString("FC-002"))
    }

    @Test
    fun admin_onTheirOwnPage_hasNoDetailsPanel_onlyMyDetails() {
        assertThat(build(isAdmin = true, isSelf = true).details).isNull()
    }

    @Test
    fun details_blankNominee_readsNotProvidedYet() {
        val details = build().details!!
        assertThat(details.single { it.label == R.string.member_fact_nominee_phone }.value).isNull()
        assertThat(build(kyc = null).details!!.drop(2).map { it.value }).containsExactly(null, null, null, null)
        assertThat(build(member = nasrin.copy(phone = "")).details!!.single { it.label == R.string.member_fact_phone }.value).isNull()
    }

    @Test
    fun details_nid_maskedUntilRevealed() {
        fun nid(revealed: Boolean) = build(revealed = revealed).details!!.single { it.label == R.string.member_fact_nid }.value
        assertThat(nid(false)).isEqualTo(UiText.DynamicString("******7890"))
        assertThat(nid(true)).isEqualTo(UiText.DynamicString("1234567890"))
    }

    @Test
    fun deposits_becomeRows() {
        val page = build()
        assertThat(page.deposits).hasSize(1)
        assertThat(page.deposits.single().id).isEqualTo("d1")
        assertThat(page.deposits.single().row.amount).isEqualTo("+৳10,000")
        assertThat(build(deposits = emptyList()).deposits).isEmpty()
    }

    @Test
    fun details_blankNid_readsNotProvidedYet_evenWithAMask() {
        val noId = kyc.copy(nidNumber = " ", maskedNid = "•••• •••• ••••")
        assertThat(build(kyc = noId).details!!.single { it.label == R.string.member_fact_nid }.value).isNull()
        assertThat(build(kyc = noId, revealed = true).details!!.single { it.label == R.string.member_fact_nid }.value).isNull()
    }

    @Test
    fun subtitle_saysWhenNoLongerActive() {
        assertThat(build(member = nasrin.copy(status = MemberStatus.INACTIVE)).subtitle)
            .isEqualTo(UiText.StringResource(R.string.member_joined_deactivated, "21 Nov 2026"))
        assertThat(build(member = nasrin.copy(status = MemberStatus.LEFT)).subtitle)
            .isEqualTo(UiText.StringResource(R.string.member_joined_left, "21 Nov 2026"))
    }
}
