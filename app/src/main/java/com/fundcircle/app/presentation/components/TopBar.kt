package com.fundcircle.app.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType

private val TopBarHeight = 52.dp

/**
 * The top bar's three slots: [navigation] on the left, [title] centred on the screen (not between
 * the slots), and up to two [actions] on the right.
 */
@Composable
fun TopBar(
    modifier: Modifier = Modifier,
    title: String? = null,
    navigation: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {}
) {
    Layout(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 6.dp),
        content = {
            Box { navigation() }
            Row(verticalAlignment = Alignment.CenterVertically) { actions() }
            Box {
                if (title != null) {
                    Text(
                        text = title,
                        style = FundCircleType.barTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
                    )
                }
            }
        }
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val nav = measurables[0].measure(loose)
        val actionRow = measurables[1].measure(loose)
        val side = maxOf(nav.width, actionRow.width)
        val titleWidth = (constraints.maxWidth - 2 * side).coerceAtLeast(0)
        val titlePlaceable = measurables[2].measure(Constraints(maxWidth = titleWidth))
        val height = maxOf(TopBarHeight.roundToPx(), nav.height, actionRow.height, titlePlaceable.height)
        layout(constraints.maxWidth, height) {
            nav.placeRelative(0, (height - nav.height) / 2)
            actionRow.placeRelative(constraints.maxWidth - actionRow.width, (height - actionRow.height) / 2)
            titlePlaceable.placeRelative((constraints.maxWidth - titlePlaceable.width) / 2, (height - titlePlaceable.height) / 2)
        }
    }
}

/** A text action in the top bar, such as "Cancel" or "Save". */
@Composable
fun TopBarTextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = DesignTokens.MinTouchTarget, minHeight = DesignTokens.MinTouchTarget)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = FundCircleType.fieldText,
            color = if (enabled) colors.onSurface else colors.outline
        )
    }
}

/** The large title on pushed screens such as Activity and Members. */
@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = FundCircleType.screenTitle,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = DesignTokens.ScreenEdge, end = DesignTokens.ScreenEdge, top = 6.dp, bottom = 10.dp)
            .semantics { heading() }
    )
}
