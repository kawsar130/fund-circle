package com.fundcircle.app.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MemberStatusTest {

    @Test
    fun activeAndInvitedMembers_countTowardTheCircle_othersDoNot() {
        assertThat(MemberStatus.ACTIVE.countsAsMember).isTrue()
        assertThat(MemberStatus.PENDING.countsAsMember).isTrue()
        assertThat(MemberStatus.INACTIVE.countsAsMember).isFalse()
        assertThat(MemberStatus.LEFT.countsAsMember).isFalse()
    }

    @Test
    fun memberCountChange_followsWhetherTheMemberStillCounts() {
        assertThat(MemberStatus.memberCountChange(MemberStatus.ACTIVE, MemberStatus.INACTIVE)).isEqualTo(-1)
        assertThat(MemberStatus.memberCountChange(MemberStatus.ACTIVE, MemberStatus.LEFT)).isEqualTo(-1)
        assertThat(MemberStatus.memberCountChange(MemberStatus.PENDING, MemberStatus.LEFT)).isEqualTo(-1)
        assertThat(MemberStatus.memberCountChange(MemberStatus.INACTIVE, MemberStatus.ACTIVE)).isEqualTo(1)
        assertThat(MemberStatus.memberCountChange(MemberStatus.LEFT, MemberStatus.ACTIVE)).isEqualTo(1)
        assertThat(MemberStatus.memberCountChange(MemberStatus.PENDING, MemberStatus.ACTIVE)).isEqualTo(0)
        assertThat(MemberStatus.memberCountChange(MemberStatus.INACTIVE, MemberStatus.LEFT)).isEqualTo(0)
        assertThat(MemberStatus.memberCountChange(MemberStatus.ACTIVE, MemberStatus.ACTIVE)).isEqualTo(0)
    }
}
