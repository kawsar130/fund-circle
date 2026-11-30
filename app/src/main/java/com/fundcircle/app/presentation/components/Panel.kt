package com.fundcircle.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType

/**
 * The rounded panel that holds rows. It sits [DesignTokens.PanelInset] from the screen edges on
 * the ground colour, with no border and no shadow.
 */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = DesignTokens.PanelInset)
            .clip(DesignTokens.PanelShape)
            .background(MaterialTheme.colorScheme.surface),
        content = content
    )
}

/** The label above a panel, with an optional figure on the right (for example a month's totals). */
@Composable
fun PanelLabel(
    text: String,
    modifier: Modifier = Modifier,
    trailing: String? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = DesignTokens.PanelLabelStart,
                end = DesignTokens.PanelLabelStart,
                top = 16.dp,
                bottom = 6.dp
            )
    ) {
        Text(
            text = text,
            style = FundCircleType.label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        if (trailing != null) {
            Text(
                text = trailing,
                style = FundCircleType.label.copy(fontWeight = FundCircleType.rowDetail.fontWeight),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
