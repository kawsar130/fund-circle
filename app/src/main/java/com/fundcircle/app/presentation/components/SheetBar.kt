package com.fundcircle.app.presentation.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fundcircle.app.presentation.theme.FundCircleType

/**
 * The bar at the top of a sheet: an optional action on each side and a centred title. Unlike
 * [TopBar] it adds no status-bar inset, since a sheet never reaches the status bar.
 */
@Composable
fun SheetBar(
    modifier: Modifier = Modifier,
    title: String? = null,
    leading: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {}
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 8.dp)
    ) {
        Box(Modifier.align(Alignment.CenterStart)) { leading() }
        if (title != null) {
            Text(
                text = title,
                style = FundCircleType.barTitle,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 72.dp)
                    .semantics { heading() }
            )
        }
        Box(Modifier.align(Alignment.CenterEnd)) { trailing() }
    }
}
