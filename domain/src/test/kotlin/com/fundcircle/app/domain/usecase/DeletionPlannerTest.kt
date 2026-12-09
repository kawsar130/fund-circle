package com.fundcircle.app.domain.usecase

import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.DeletionCase
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.testutil.aCircle
import com.fundcircle.app.testutil.aMember
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DeletionPlannerTest {

    private val uid = "me-uid"
    private val email = "me@x.com"

    private fun circle(
        id: String,
        adminId: String = uid,
        adminEmail: String = email,
        emails: List<String> = listOf(email),
        hadOtherMembers: Boolean = true
    ) = aCircle(
        id = id, name = id, description = null, currency = Currency.BDT, adminId = adminId, adminEmail = adminEmail,
        memberEmails = emails, memberCount = emails.size, totalDeposits = 0L, totalExpenses = 0L, recordedBalance = 0L,
        isLocked = false, createdAt = 1L, hadOtherMembers = hadOtherMembers
    )

    private fun member(userId: String, email: String, status: MemberStatus = MemberStatus.ACTIVE, role: MemberRole = MemberRole.MEMBER) =
        aMember(
            memberDocId = userId, memberCode = "FC-$userId", email = email, name = userId, role = role, status = status,
            totalContributed = 0L, joinedAt = 1L, lastActiveAt = 1L
        )

    private val me = member(uid, email, role = MemberRole.ADMIN)

    private fun plan(vararg circles: Pair<FundCircle, List<CircleMember>>) =
        DeletionPlanner.plan(circles.map { it.first }, circles.associate { it.first.id to it.second }, uid, email)

    @Test
    fun aCircleOnlyEverYours_isOnlyYours() {
        val result = plan(circle("mine", hadOtherMembers = false) to listOf(me)).single()

        assertThat(result.case).isEqualTo(DeletionCase.ONLY_YOURS)
        assertThat(result.self).isEqualTo(me)
    }

    @Test
    fun aCircleYouManageAlone_thatWasShared_isLastOne() {
        val left = member("old", "old@x.com", MemberStatus.LEFT)

        val result = plan(circle("was-shared", hadOtherMembers = true) to listOf(me, left)).single()

        assertThat(result.case).isEqualTo(DeletionCase.LAST_ONE)
        assertThat(result.pendingInvites).isEmpty()
    }

    @Test
    fun aCircleWithAnActiveMember_isHandOver_withThemAsCandidate() {
        val nasrin = member("n", "n@x.com")

        val result = plan(circle("shared", emails = listOf(email, "n@x.com")) to listOf(me, nasrin)).single()

        assertThat(result.case).isEqualTo(DeletionCase.HAND_OVER)
        assertThat(result.candidates).containsExactly(nasrin)
    }

    @Test
    fun deactivatedAndInvitedOnly_isLastOne_withTheInvitesToCancel() {
        val off = member("off", "off@x.com", MemberStatus.INACTIVE)
        val invited = member("inv", "inv@x.com", MemberStatus.PENDING)

        val result = plan(circle("quiet", emails = listOf(email, "off@x.com", "inv@x.com")) to listOf(me, off, invited)).single()

        assertThat(result.case).isEqualTo(DeletionCase.LAST_ONE)
        assertThat(result.candidates).isEmpty()
        assertThat(result.pendingInvites).containsExactly(invited)
    }

    @Test
    fun aCircleYouDontManage_isLeave() {
        val boss = member("boss", "boss@x.com", role = MemberRole.ADMIN)
        val meAsMember = member(uid, email)

        val result = plan(
            circle("theirs", adminId = "boss", adminEmail = "boss@x.com", emails = listOf("boss@x.com", email)) to listOf(boss, meAsMember)
        ).single()

        assertThat(result.case).isEqualTo(DeletionCase.LEAVE)
        assertThat(result.self).isEqualTo(meAsMember)
    }

    @Test
    fun adminByEmailAfterATransfer_countsAsAdmin() {
        // Ownership came to me by email while I was invited; adminId holds my invite's generated id.
        val meInvited = member("invite-7", "Me@X.com", role = MemberRole.ADMIN)
        val other = member("o", "o@x.com")

        val result = plan(circle("transferred", adminId = "invite-7", adminEmail = "ME@x.com", emails = listOf(email, "o@x.com")) to listOf(meInvited, other))
            .single()

        assertThat(result.case).isEqualTo(DeletionCase.HAND_OVER)
        assertThat(result.self).isEqualTo(meInvited)
    }

    @Test
    fun yourOwnRecord_isNeverACandidate() {
        // My record under another id, matched by email: still me, never someone to hand over to.
        val meByEmail = member("invite-9", email)

        val result = plan(circle("odd", emails = listOf(email)) to listOf(me, meByEmail)).single()

        assertThat(result.candidates).isEmpty()
        assertThat(result.case).isEqualTo(DeletionCase.LAST_ONE)
    }

    @Test
    fun theCirclesKeepTheirOrder() {
        val result = plan(
            circle("b", hadOtherMembers = false) to listOf(me),
            circle("a", adminId = "x", adminEmail = "x@x.com", emails = listOf("x@x.com", email)) to listOf(member(uid, email))
        )

        assertThat(result.map { it.circle.id }).containsExactly("b", "a").inOrder()
    }
}
