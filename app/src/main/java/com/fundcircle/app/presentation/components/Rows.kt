package com.fundcircle.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fundcircle.app.R
import com.fundcircle.app.presentation.common.AcceptEdit
import com.fundcircle.app.presentation.common.MoneyDirection
import com.fundcircle.app.presentation.common.limitedEdit
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.fundcircle.app.presentation.theme.FundCircleType

/** Test tag on the chevron that marks a row as opening something. */
internal const val CHEVRON_TEST_TAG = "chevron"

/** What sits at the start of an [EntryRow]: a person's initials, or an icon for an expense. */
sealed interface RowLeading {
    data class Person(val initials: String, val isSelf: Boolean = false) : RowLeading
    data class Icon(val icon: ImageVector) : RowLeading
}

/** Hairline at the top of a row, starting at [inset] (where the row's text starts). */
/** A 1dp Line hairline along the top, starting [inset] from the start edge. */
internal fun Modifier.topDivider(show: Boolean, color: Color, inset: Dp): Modifier =
    if (!show) this else drawBehind {
        val y = 0.5.dp.toPx()
        drawLine(color, Offset(inset.toPx(), y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
    }

private fun Modifier.rowClick(onClick: (() -> Unit)?): Modifier =
    if (onClick == null) this else clickable(role = Role.Button, onClick = onClick)

@Composable
internal fun Chevron() {
    Icon(
        imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.outline,
        modifier = Modifier
            .size(20.dp)
            .testTag(CHEVRON_TEST_TAG)
    )
}

/**
 * One entry in a list: who or what, a detail line, and the signed amount. Money in is green,
 * money out is ink; a reversed entry is struck through in Ink 2. The amount never shortens, the
 * title does.
 */
@Composable
fun EntryRow(
    title: String,
    detail: String,
    amount: String,
    direction: MoneyDirection,
    leading: RowLeading,
    modifier: Modifier = Modifier,
    isReversed: Boolean = false,
    isPendingSync: Boolean = false,
    showDivider: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val reversedLabel = stringResource(R.string.entry_row_reversed)
    val detailText = if (isPendingSync) {
        stringResource(R.string.entry_row_with_status, detail, stringResource(R.string.entry_row_waiting_to_sync))
    } else {
        detail
    }
    val decoration = if (isReversed) TextDecoration.LineThrough else null
    val amountColor = when {
        isReversed -> colors.onSurfaceVariant
        direction == MoneyDirection.In -> FundCircleTheme.colors.moneyIn
        else -> colors.onSurface
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = DesignTokens.MinTouchTarget)
            .topDivider(showDivider, colors.outlineVariant, DesignTokens.RowDividerInsetWithAvatar)
            .rowClick(onClick)
            .semantics(mergeDescendants = true) { if (isReversed) stateDescription = reversedLabel }
            .padding(horizontal = DesignTokens.RowPaddingHorizontal, vertical = DesignTokens.RowPaddingVertical),
        horizontalArrangement = Arrangement.spacedBy(DesignTokens.RowGap),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (leading) {
            is RowLeading.Person -> Avatar(initials = leading.initials, isSelf = leading.isSelf)
            is RowLeading.Icon -> Box(
                modifier = Modifier
                    .size(DesignTokens.AvatarSize)
                    .clip(CircleShape)
                    .background(colors.background),
                contentAlignment = Alignment.Center
            ) {
                Icon(leading.icon, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(15.dp))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = FundCircleType.rowTitle.copy(textDecoration = decoration),
                color = if (isReversed) colors.onSurfaceVariant else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(text = detailText, style = FundCircleType.rowDetail, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(
            text = amount,
            style = FundCircleType.rowAmount.copy(textDecoration = decoration),
            color = amountColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

/** Text that opens something, with a chevron. A danger row (such as "Reverse entry") has none. */
@Composable
fun LinkRow(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    isDanger: Boolean = false,
    showDivider: Boolean = false,
    /** What TalkBack says the tap does, when the text alone doesn't (e.g. "Open in browser"). */
    onClickLabel: String? = null
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = DesignTokens.MinTouchTarget)
            .topDivider(showDivider, colors.outlineVariant, DesignTokens.RowPaddingHorizontal)
            .clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
            .padding(horizontal = DesignTokens.RowPaddingHorizontal, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = text, style = FundCircleType.rowTitle, color = if (isDanger) colors.error else colors.onSurface)
            if (detail != null) {
                Text(text = detail, style = FundCircleType.rowDetail, color = colors.onSurfaceVariant)
            }
        }
        if (!isDanger) Chevron()
    }
}

/**
 * A label with its value on the right. Rows that open a picker get a chevron. An [error] takes the
 * value's place, in Danger.
 */
@Composable
fun FieldRow(
    label: String,
    value: String?,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
    onClick: (() -> Unit)? = null,
    showDivider: Boolean = false,
    enabled: Boolean = true
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = DesignTokens.MinTouchTarget)
            .topDivider(showDivider, colors.outlineVariant, DesignTokens.RowPaddingHorizontal)
            .rowClick(onClick.takeIf { enabled })
            .semantics(mergeDescendants = true) {
                // Shown but off (the Currency row while a circle is being created): TalkBack says so.
                if (!enabled) disabled()
                // A new error is read out after Save, not only when the row is reached.
                if (error != null) {
                    error(error)
                    liveRegion = LiveRegionMode.Polite
                }
            }
            .padding(horizontal = DesignTokens.RowPaddingHorizontal, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Shown but not tappable (say, while a circle is being created): the chevron stays, the label quietens.
        Text(text = label, style = FundCircleType.fieldText, color = if (enabled) colors.onSurface else colors.onSurfaceVariant)
        val (shown, color) = when {
            error != null -> error to colors.error
            value != null -> value to colors.onSurfaceVariant
            else -> placeholder to colors.outline
        }
        Text(
            text = shown.orEmpty(),
            style = FundCircleType.fieldText,
            color = color,
            textAlign = TextAlign.End,
            // The row's error property already says it; the visible text would make TalkBack read it twice.
            modifier = Modifier
                .weight(1f)
                .then(if (error != null) Modifier.semantics { hideFromAccessibility() } else Modifier)
        )
        if (onClick != null) Chevron()
    }
}

/**
 * A label with a text input on the right, for notes, reasons and names. [filter] is the ViewModel's
 * rule for what the field may hold (digits only, say), so the field applies it as the person types.
 */
@Composable
fun FieldInputRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    error: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    showDivider: Boolean = false,
    singleLine: Boolean = false,
    enabled: Boolean = true,
    autoFocus: Boolean = false,
    maxLength: Int = Int.MAX_VALUE,
    filter: (String) -> String = { it }
) {
    val colors = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }
    // Text set from outside (a reset, say) still wins, as with a plain String field.
    val state = rememberSyncedTextFieldState(value, onValueChange)
    // A keystroke refused at [maxLength] leaves the field, cursor included, as it was.
    val currentFilter by rememberUpdatedState(filter)
    val acceptEdit = remember(maxLength) { AcceptEdit { previous, proposed -> limitedEdit(previous, currentFilter(proposed), maxLength) } }
    val keyboard = LocalSoftwareKeyboardController.current
    // Focus once each time the row appears (again after rotation); turning it off and on doesn't refocus.
    var focusedOnce by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = DesignTokens.MinTouchTarget)
            .topDivider(showDivider, colors.outlineVariant, DesignTokens.RowPaddingHorizontal)
            // The whole row is the touch target, not just the one-line field (Invariant 7).
            .clickable(enabled = enabled, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                focusRequester.requestFocus()
            }
            // The live region sits on the row TalkBack already knows, not on the error text: a node that
            // first appears with a live region is not announced, a known node that gains one is.
            .semantics { if (error != null) liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = DesignTokens.RowPaddingHorizontal, vertical = 13.dp)
    ) {
        if (autoFocus && enabled && !focusedOnce) {
            LaunchedEffect(Unit) {
                focusedOnce = true
                focusRequester.requestFocus()
                // Focus alone may not open the keyboard on Android 8–10.
                keyboard?.show()
            }
        }
        // A field that can't be edited reads in the quieter Ink 2.
        val textColor = if (enabled) colors.onSurface else colors.onSurfaceVariant
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text = label, style = FundCircleType.fieldText, color = textColor)
            BasicTextField(
                state = state,
                inputTransformation = acceptEdit,
                textStyle = FundCircleType.fieldText.copy(color = textColor, textAlign = TextAlign.End),
                cursorBrush = SolidColor(colors.onSurface),
                keyboardOptions = keyboardOptions,
                lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
                enabled = enabled,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    .semantics {
                        contentDescription = label
                        if (error != null) error(error)
                    },
                decorator = { field ->
                    Box(contentAlignment = Alignment.CenterEnd) {
                        if (state.text.isEmpty() && placeholder != null) {
                            Text(text = placeholder, style = FundCircleType.fieldText, color = colors.outline, textAlign = TextAlign.End)
                        }
                        field()
                    }
                }
            )
        }
        if (error != null) {
            Text(
                text = error,
                style = FundCircleType.rowDetail,
                color = colors.error,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * One choice of several: its name, an optional quiet detail, and a check mark when chosen. Read out as a
 * radio button, or as a plain button when [asAction] is true (a list of actions).
 */
@Composable
fun CheckRow(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = false,
    detail: String? = null,
    asAction: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier) {
        if (showDivider) {
            Row(
                Modifier
                    .padding(start = DesignTokens.RowPaddingHorizontal)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.outlineVariant)
            ) {}
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = DesignTokens.MinTouchTarget)
                .then(
                    if (asAction) Modifier.clickable(role = Role.Button, onClick = onClick)
                    else Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                )
                .padding(horizontal = DesignTokens.RowPaddingHorizontal, vertical = DesignTokens.RowPaddingVertical),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(text, style = FundCircleType.rowTitle, color = colors.onSurface)
                if (detail != null) {
                    Text(detail, style = FundCircleType.rowDetail, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (selected) {
                Icon(Icons.Outlined.Check, contentDescription = null, tint = colors.onSurface, modifier = Modifier.size(20.dp))
            }
        }
    }
}
