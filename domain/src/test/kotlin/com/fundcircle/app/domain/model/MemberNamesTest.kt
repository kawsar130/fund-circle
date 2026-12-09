package com.fundcircle.app.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MemberNamesTest {

    @Test
    fun display_dropsMemberIdSuffix() {
        assertThat(MemberNames.display("Kawsar Ahmed (FC-001)")).isEqualTo("Kawsar Ahmed")
        assertThat(MemberNames.display("Nasrin Akter(FC-12)")).isEqualTo("Nasrin Akter")
    }

    @Test
    fun display_keepsOtherBrackets() {
        assertThat(MemberNames.display("Rahim (Dhaka)")).isEqualTo("Rahim (Dhaka)")
        assertThat(MemberNames.display("Rahim (FC)")).isEqualTo("Rahim (FC)")
        assertThat(MemberNames.display("Rahim (FC-001) Khan")).isEqualTo("Rahim (FC-001) Khan")
    }

    @Test
    fun display_plainNameUnchanged() {
        assertThat(MemberNames.display("Nasrin Akter")).isEqualTo("Nasrin Akter")
        assertThat(MemberNames.display("  Nasrin Akter ")).isEqualTo("Nasrin Akter")
    }
}
