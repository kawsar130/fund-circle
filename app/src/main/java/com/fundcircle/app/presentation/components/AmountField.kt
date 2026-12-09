package com.fundcircle.app.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import com.fundcircle.app.presentation.common.AcceptEdit
import com.fundcircle.app.presentation.common.AmountInput
import com.fundcircle.app.presentation.common.GroupedDigitsTransformation
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType

/**
 * The amount opens a digits-only pad. NumberPassword is the only Android pad without a "." or "," key;
 * with a plain number pad, typing 12.5 one key at a time would enter 125 (whole amounts only, Invariant 1).
 */
internal val AmountFieldKeyboard = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)

/**
 * The large amount on the New entry sheet. It holds whole-unit digits only: typed or pasted text
 * goes through [AmountInput.accept] before the field takes it, and the number shows with thousands
 * separators ([GroupedDigitsTransformation]). It stays on
 * one line and shrinks to fit, never below 40sp. [contentDescription] names the field for TalkBack.
 */
@Composable
fun AmountField(
    contentDescription: String,
    digits: String,
    onDigitsChange: (String) -> Unit,
    currencySymbol: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() }
) {
    val colors = MaterialTheme.colorScheme
    val state = rememberSyncedTextFieldState(digits, onDigitsChange)
    val acceptDigits = remember { AcceptEdit(AmountInput::accept) }
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            // Tapping anywhere on the amount focuses it, even when it is empty.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                focusRequester.requestFocus()
            }
            .padding(horizontal = DesignTokens.ScreenEdge),
        contentAlignment = Alignment.Center
    ) {
        val shown = GroupedDigitsTransformation.grouped(state.text.toString())
        val fitted = rememberFittingFontSize(
            text = amountText(currencySymbol, shown.ifEmpty { "0" }, colors.outline),
            style = FundCircleType.entryAmount,
            maxWidthPx = constraints.maxWidth
        )
        val style = FundCircleType.entryAmount.copy(fontSize = fitted, color = colors.onSurface)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = currencySymbol + HAIR_SPACE,
                style = style.copy(fontWeight = FontWeight.Normal, color = colors.outline),
                maxLines = 1
            )
            BasicTextField(
                state = state,
                inputTransformation = acceptDigits,
                textStyle = style,
                lineLimits = TextFieldLineLimits.SingleLine,
                cursorBrush = SolidColor(colors.onSurface),
                outputTransformation = GroupedDigitsTransformation,
                keyboardOptions = AmountFieldKeyboard,
                // Hug the digits so the symbol and number stay centred together.
                modifier = Modifier
                    .width(IntrinsicSize.Min)
                    .focusRequester(focusRequester)
                    .semantics { this.contentDescription = contentDescription }
            )
        }
    }
}
