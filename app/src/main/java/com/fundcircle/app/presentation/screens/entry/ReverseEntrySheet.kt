package com.fundcircle.app.presentation.screens.entry

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.presentation.common.AcceptEdit
import com.fundcircle.app.presentation.common.limitedEdit
import com.fundcircle.app.presentation.components.ButtonTone
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.PrimaryButton
import com.fundcircle.app.presentation.components.SheetBar
import com.fundcircle.app.presentation.components.SheetBarsFollowTheme
import com.fundcircle.app.presentation.components.TopBarTextAction
import com.fundcircle.app.presentation.components.rememberFullSheetState
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType

/** The reason rule of [com.fundcircle.app.domain.usecase.ReverseEntryUseCase]: 5 to 250 characters after trimming. */
private const val MIN_REASON = 5
private const val MAX_REASON = 250

/**
 * Reverse entry (spec 6.6): a title, one sentence, the reason, and a Danger button that is enabled
 * once the reason is long enough. [error] shows only after a failed attempt.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReverseEntrySheet(
    isReversing: Boolean,
    error: UiText?,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val reversing by rememberUpdatedState(isReversing)

    ModalBottomSheet(
        // Reached only after confirmValueChange allowed the sheet to hide.
        onDismissRequest = onDismiss,
        // While reversing, the sheet stays: a swipe or a tap outside does nothing.
        sheetState = rememberFullSheetState(
            confirmValueChange = { it != SheetValue.Hidden || !reversing }
        ),
        shape = DesignTokens.SheetShape,
        containerColor = MaterialTheme.colorScheme.background,
        // The sheet's own Back hides it without asking confirmValueChange, which would leave a hidden
        // sheet behind while reversing. The content's BackHandler decides instead.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false)
    ) {
        SheetBarsFollowTheme()
        ReverseEntryContent(
            isReversing = isReversing,
            error = error,
            onConfirm = onConfirm,
            onCancel = { if (!reversing) onDismiss() }
        )
    }
}

/** The sheet's content: Back and Cancel close it, unless the entry is being reversed. */
@Composable
internal fun ReverseEntryContent(
    isReversing: Boolean,
    error: UiText?,
    onConfirm: (String) -> Unit,
    onCancel: () -> Unit
) {
    val reason = rememberTextFieldState()
    // A long paste keeps what fits; typing into a full reason is refused, cursor and all.
    val limit = remember { AcceptEdit { previous, proposed -> limitedEdit(previous, proposed, MAX_REASON) } }
    val colors = MaterialTheme.colorScheme
    val reasonName = stringResource(R.string.reverse_reason)
    val errorText = error?.asString()
    BackHandler { if (!isReversing) onCancel() }

    Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
        SheetBar(
            leading = {
                TopBarTextAction(text = stringResource(R.string.reverse_cancel), onClick = onCancel, enabled = !isReversing)
            }
        )
        Text(
            text = stringResource(R.string.reverse_title),
            style = FundCircleType.screenTitle,
            color = colors.onSurface,
            modifier = Modifier.padding(horizontal = DesignTokens.ScreenEdge)
        )
        Text(
            text = stringResource(R.string.reverse_body),
            style = FundCircleType.rowDetail,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = DesignTokens.ScreenEdge, end = DesignTokens.ScreenEdge, top = 8.dp, bottom = 20.dp)
        )
        Panel {
            Box(Modifier.padding(horizontal = DesignTokens.RowPaddingHorizontal, vertical = 12.dp)) {
                if (reason.text.isEmpty()) {
                    Text(stringResource(R.string.reverse_reason_placeholder), style = FundCircleType.fieldText, color = colors.outline)
                }
                BasicTextField(
                    state = reason,
                    inputTransformation = limit,
                    textStyle = FundCircleType.fieldText.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.onSurface),
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 6),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = DesignTokens.MinTouchTarget)
                        .semantics {
                            contentDescription = reasonName
                            if (errorText != null) error(errorText)
                        }
                )
            }
        }
        if (errorText != null) {
            Text(
                text = errorText,
                style = FundCircleType.rowDetail,
                color = colors.error,
                modifier = Modifier.padding(start = DesignTokens.PanelLabelStart, end = DesignTokens.ScreenEdge, top = 8.dp)
            )
        }
        PrimaryButton(
            text = stringResource(R.string.reverse_entry),
            onClick = { onConfirm(reason.text.toString().trim()) },
            enabled = reason.text.trim().length >= MIN_REASON && !isReversing,
            tone = ButtonTone.Danger,
            modifier = Modifier.padding(start = DesignTokens.ScreenEdge, end = DesignTokens.ScreenEdge, top = 24.dp)
        )
    }
}
