package com.fundcircle.app.data.mapper

import com.fundcircle.app.data.dto.FundCircleDto
import com.fundcircle.app.data.dto.toDomain
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FundCircleDtoMapperTest {

    @Test
    fun aCircleWithoutTheField_countsAsShared() {
        // Every circle made before the field existed may have had other members: never deletable.
        assertThat(FundCircleDto(fundId = "f").toDomain().hadOtherMembers).isTrue()
    }

    @Test
    fun aCircleThatNeverHadAnotherMember_staysSo() {
        assertThat(FundCircleDto(fundId = "f", hadOtherMembers = false).toDomain().hadOtherMembers).isFalse()
    }
}
