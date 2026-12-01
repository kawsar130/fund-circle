package com.fundcircle.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType

/** Ink for every action; Danger only for destructive ones. */
enum class ButtonTone { Ink, Danger }

private const val DISABLED_ALPHA = 0.38f

/** The full-width pill used for the main action of a sheet or screen. */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: ButtonTone = ButtonTone.Ink,
    leading: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val container = if (tone == ButtonTone.Danger) colors.error else colors.onSurface
    val content = if (tone == ButtonTone.Danger) colors.onError else colors.surface
    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = DesignTokens.PrimaryButtonHeight)
            .clip(CircleShape)
            .background(if (enabled) container else container.copy(alpha = DISABLED_ALPHA))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        if (leading == null) {
            Text(text = text, style = FundCircleType.button, color = content, textAlign = TextAlign.Center)
        } else {
            // A mark such as Google's sits before the words, 8dp apart, centred together.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                leading()
                Text(text = text, style = FundCircleType.button, color = content, textAlign = TextAlign.Center)
            }
        }
    }
}

/**
 * The floating pill with a leading icon, such as "Add entry". Callers place it centred, 24dp
 * above the navigation-bar insets.
 */
@Composable
fun FloatingPrimaryButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .defaultMinSize(minHeight = DesignTokens.PrimaryButtonHeight)
            .shadow(elevation = 8.dp, shape = CircleShape)
            .clip(CircleShape)
            .background(colors.onSurface)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 20.dp, end = 26.dp, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = colors.surface, modifier = Modifier.size(18.dp))
        Text(text = text, style = FundCircleType.button, color = colors.surface, maxLines = 1)
    }
}

/** A 40dp panel-coloured circle holding an icon, with a 48dp touch area. */
@Composable
fun RoundIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(DesignTokens.MinTouchTarget)
            .clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(DesignTokens.RoundIconButtonSize)
                .clip(CircleShape)
                .background(colors.surface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                // Off reads as the quieter Ink 3, like the app's other unavailable actions.
                tint = if (enabled) colors.onSurface else colors.outline,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
