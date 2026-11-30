@file:OptIn(ExperimentalTextApi::class)

package com.fundcircle.app.presentation.theme

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.fundcircle.app.R

/**
 * Anek Bangla is the app's only typeface. It draws English, Bangla and the taka sign in one
 * design. The bundled file is variable (weight 100–800, width 75–125), so each family fixes a
 * width and lists the weights the type scale uses.
 */
private fun anekFamily(width: Float, vararg weights: FontWeight): FontFamily = FontFamily(
    weights.map { weight ->
        Font(
            resId = R.font.anek_bangla_variable,
            weight = weight,
            style = FontStyle.Normal,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight.weight),
                FontVariation.width(width)
            )
        )
    }
)

/** Body text, labels and buttons. */
val AnekBangla: FontFamily = anekFamily(100f, FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold)

/** The large balance and entry amounts. */
val AnekBanglaNarrow: FontFamily = anekFamily(86f, FontWeight.Normal, FontWeight.SemiBold)

/** Large screen titles. */
val AnekBanglaTitle: FontFamily = anekFamily(90f, FontWeight.SemiBold)
