package com.fundcircle.app.presentation.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fundcircle.app.R
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType

/**
 * How many characters remain, but only once [showWithin] or fewer are left; null otherwise. Spec 6.7
 * shows no helper text before a save, so the counter stays out of the way until it matters.
 */
fun charactersLeftToShow(length: Int, max: Int, showWithin: Int = 20): Int? =
    (max - length).takeIf { it in 0..showWithin }

/** "12 left" in Ink 3 under a text field near its limit; nothing otherwise. */
@Composable
fun CharactersLeft(length: Int, max: Int, modifier: Modifier = Modifier) {
    val left = charactersLeftToShow(length, max) ?: return
    Text(
        text = pluralStringResource(R.plurals.common_characters_left, left, left),
        style = FundCircleType.rowDetail,
        color = MaterialTheme.colorScheme.outline,
        textAlign = TextAlign.End,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = DesignTokens.RowPaddingHorizontal, end = DesignTokens.RowPaddingHorizontal, bottom = 10.dp)
    )
}
