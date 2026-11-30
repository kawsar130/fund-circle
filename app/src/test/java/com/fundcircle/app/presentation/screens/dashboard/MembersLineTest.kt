package com.fundcircle.app.presentation.screens.dashboard

import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MembersLineTest {

    private fun member(name: String, email: String, joinedAt: Long, status: MemberStatus = MemberStatus.ACTIVE) = CircleMember(
        userId = email, memberId = "FC", email = email, name = name, role = MemberRole.MEMBER, status = status,
        totalContributed = 0L, joinedAt = joinedAt, lastActiveAt = 0L
    )

    private val self = member("Kawsar Ahmed", "ka@example.com", joinedAt = 1L)

    @Test
    fun build_countsActiveMembersOnly() {
        val members = listOf(self) + (2..5).map { member("Member $it", "m$it@example.com", it.toLong()) } +
            member("Gone Person", "gone@example.com", 9L, MemberStatus.LEFT)

        assertThat(MembersLine.build(members, selfEmail = "ka@example.com").count).isEqualTo(5)
    }

    @Test
    fun build_showsFourOthersFirst_byJoinDate() {
        val others = listOf(
            member("Tanvir Hasan", "th@example.com", 4L),
            member("Nasrin Akter", "na@example.com", 2L),
            member("Rahim Uddin", "ru@example.com", 3L),
            member("Farhana Islam", "fi@example.com", 5L),
            member("Zara Khan", "zk@example.com", 6L)
        )
        val result = MembersLine.build(listOf(self) + others, selfEmail = "KA@example.com")

        assertThat(result.initials).containsExactly("NA", "RU", "TH", "FI").inOrder()
    }

    @Test
    fun build_aloneInCircle_showsSelf() {
        val result = MembersLine.build(listOf(self), selfEmail = "ka@example.com")
        assertThat(result.initials).containsExactly("KA")
        assertThat(result.count).isEqualTo(1)
    }
}
