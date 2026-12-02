package com.fundcircle.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.fundcircle.app.presentation.theme.FundCircleType

private const val MAX_STACKED_AVATARS = 4

/** Initials in a circle. Your own avatar is ink with panel-coloured initials; others are grey. */
@Composable
fun Avatar(
    initials: String,
    modifier: Modifier = Modifier,
    isSelf: Boolean = false,
    size: Dp = DesignTokens.AvatarSize
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            // Decorative: the row or button around it says who it is, so TalkBack never spells initials.
            .clearAndSetSemantics {}
            .size(size)
            .clip(CircleShape)
            .background(if (isSelf) colors.onSurface else FundCircleTheme.colors.avatar),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = avatarInitialsStyle(size),
            color = if (isSelf) colors.surface else colors.onSurface,
            maxLines = 1
        )
    }
}

/** Up to four overlapping avatars, each ringed in the ground colour so the overlap stays clean. */
@Composable
fun AvatarStack(
    initials: List<String>,
    modifier: Modifier = Modifier
) {
    val ring = MaterialTheme.colorScheme.background
    // Negative spacing (not offsets) so the stack's width is what it shows and it centres properly.
    Row(modifier = modifier.clearAndSetSemantics {}, horizontalArrangement = Arrangement.spacedBy(-DesignTokens.StackAvatarOverlap)) {
        initials.take(MAX_STACKED_AVATARS).forEachIndexed { index, each ->
            Avatar(
                initials = each,
                size = DesignTokens.StackAvatarSize,
                modifier = Modifier
                    .zIndex(index.toFloat())
                    .border(2.dp, ring, CircleShape)
            )
        }
    }
}

/** Initials keep their proportion to the circle: 11sp at 32dp, 22sp on Member's 64dp avatar. */
internal fun avatarInitialsStyle(size: Dp): TextStyle {
    val scale = size / DesignTokens.AvatarSize
    val base = FundCircleType.avatarInitials
    return base.copy(fontSize = base.fontSize * scale, lineHeight = base.lineHeight * scale)
}
