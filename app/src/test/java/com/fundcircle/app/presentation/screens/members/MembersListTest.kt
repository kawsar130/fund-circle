package com.fundcircle.app.presentation.screens.members

import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.testutil.aMember
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MembersListTest {

    private fun member(
        n: Int,
        name: String,
        status: MemberStatus = MemberStatus.ACTIVE,
        role: MemberRole = MemberRole.MEMBER,
        total: Long = 1_000L,
        deposits: Long = 1L,
        phone: String = "0171000000$n"
    ) = aMember(
        memberDocId = "u$n", memberCode = "FC-00$n", email = "m$n@x.com", name = name, phone = phone, role = role,
        status = status, totalContributed = total, depositCount = deposits, joinedAt = 1L, lastActiveAt = 1L
    )

    private val kawsar = member(1, "Kawsar Ahmed", role = MemberRole.ADMIN, total = 25_000L, deposits = 3L)
    private val nasrin = member(2, "Nasrin Akter", total = 0L, deposits = 0L)
    private val rahim = member(3, "Rahim Uddin", status = MemberStatus.PENDING, total = 0L, deposits = 0L)
    private val karim = member(4, "Karim Mia", status = MemberStatus.INACTIVE)
    private val salma = member(5, "Salma Begum (FC-005)", status = MemberStatus.LEFT)
    private val all = listOf(kawsar, nasrin, rahim, karim, salma)

    private fun build(members: List<CircleMember> = all, query: String = "", selfUid: String? = "u2", selfEmail: String? = "m2@x.com", adminId: String = "u1") =
        MembersList.build(members, selfUid, selfEmail, adminId, query)

    @Test
    fun build_self_isYou() {
        val row = build().active.single { it.memberDocId == "u2" }
        assertThat(row.name).isEqualTo(UiText.StringResource(R.string.entry_row_you))
        assertThat(row.isSelf).isTrue()
        assertThat(build().active.single { it.memberDocId == "u1" }.name).isEqualTo(UiText.DynamicString("Kawsar Ahmed"))
    }

    @Test
    fun build_self_matchesByEmailWhenUidDiffers() {
        val row = build(selfUid = "other", selfEmail = "M2@X.COM").active.single { it.memberDocId == "u2" }
        assertThat(row.isSelf).isTrue()
    }

    @Test
    fun build_zeroDeposits_saysNoDepositsYet() {
        assertThat(build().active.single { it.memberDocId == "u2" }.line).isEqualTo(MemberLine.NoDeposits)
        assertThat(build().active.single { it.memberDocId == "u1" }.line).isEqualTo(MemberLine.Totals(25_000L, 3L))
    }

    @Test
    fun build_pending_isInvited_inFirstPanel() {
        val row = build().active.single { it.memberDocId == "u3" }
        assertThat(row.line).isEqualTo(MemberLine.Invited)
    }

    @Test
    fun build_inactiveAndLeft_goToSecondPanel() {
        val content = build()
        assertThat(content.active.map { it.memberDocId }).containsExactly("u1", "u2", "u3").inOrder()
        assertThat(content.noLongerActive.map { it.memberDocId }).containsExactly("u4", "u5").inOrder()
    }

    @Test
    fun build_admin_isMarked() {
        assertThat(build().active.filter { it.isAdmin }.map { it.memberDocId }).containsExactly("u1")
        // A stale role field: the circle's admin id still marks them.
        val staleRole = listOf(kawsar.copy(role = MemberRole.MEMBER), nasrin)
        assertThat(build(staleRole).active.filter { it.isAdmin }.map { it.memberDocId }).containsExactly("u1")
    }

    @Test
    fun build_keepsStoredOrder() {
        val reversed = all.reversed()
        assertThat(build(reversed).active.map { it.memberDocId }).containsExactly("u3", "u2", "u1").inOrder()
    }

    @Test
    fun build_query_matchesNamePhoneEmailNumber() {
        assertThat(build(query = "nasrin").active.map { it.memberDocId }).containsExactly("u2")
        assertThat(build(query = "01710000003").active.map { it.memberDocId }).containsExactly("u3")
        assertThat(build(query = "m4@x").noLongerActive.map { it.memberDocId }).containsExactly("u4")
        assertThat(build(query = "FC-001").active.map { it.memberDocId }).containsExactly("u1")
        assertThat(build(query = "  ").active).hasSize(3)
    }

    @Test
    fun build_namesDropMemberIdSuffix() {
        val row = build().noLongerActive.single { it.memberDocId == "u5" }
        assertThat(row.name).isEqualTo(UiText.DynamicString("Salma Begum"))
        assertThat(row.initials).isEqualTo("SB")
    }

    @Test
    fun build_blankName_usesEmail() {
        val row = build(listOf(nasrin.copy(name = " ")), selfUid = null, selfEmail = null).active.single()
        assertThat(row.name).isEqualTo(UiText.DynamicString("m2@x.com"))
    }
}
