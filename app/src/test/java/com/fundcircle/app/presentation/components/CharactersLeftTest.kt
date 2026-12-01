package com.fundcircle.app.presentation.components

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class CharactersLeftTest {

    @Test
    fun counter_showsOnlyNearTheLimit() {
        assertThat(charactersLeftToShow(length = 200, max = 250)).isNull()
        assertThat(charactersLeftToShow(length = 229, max = 250)).isNull()
        assertThat(charactersLeftToShow(length = 230, max = 250)).isEqualTo(20)
        assertThat(charactersLeftToShow(length = 231, max = 250)).isEqualTo(19)
        assertThat(charactersLeftToShow(length = 250, max = 250)).isEqualTo(0)
    }
}
