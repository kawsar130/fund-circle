package com.fundcircle.app.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ShapesTest {

    /**
     * Material dialogs, date pickers and bottom sheets take their corners from `extraLarge`.
     * A pill-sized radius there turns dialogs into blobs and clips the date picker's title
     * and buttons. Pills use [DesignTokens.PillShape] instead.
     */
    @Test
    fun extraLarge_isTheDialogCornerRadius_notAPill() {
        assertThat(Shapes.extraLarge).isEqualTo(RoundedCornerShape(28.dp))
    }
}
