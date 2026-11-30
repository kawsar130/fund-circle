package com.fundcircle.app.presentation.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType

/** The large amounts stay at or above this size whenever the whole number fits; spec section 4.2. */
internal val MinAmountSize = 40.sp

/**
 * Below [MinAmountSize] only when the whole number still would not fit (a narrow phone with the
 * largest text): a smaller amount is better than one with its last digits cut off.
 */
private val LastResortAmountSize = 16.sp

private val ShrinkStep = 2.sp

/** A real minus sign (U+2212). */
private const val MINUS_SIGN = "\u2212"

/** A hair space between the currency symbol and the number in the large amounts. */
internal const val HAIR_SPACE = " "

/** The symbol at weight 400 in [symbolColor], then the number in the style's own weight. */
internal fun amountText(symbol: String, number: String, symbolColor: Color): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = symbolColor)) { append(symbol + HAIR_SPACE) }
    append(number)
}

/**
 * The largest size from [style]'s own down to [MinAmountSize] at which [text] fits on one line in
 * [maxWidthPx], stepping down 2sp at a time. If it still does not fit, keeps stepping down to
 * [LastResortAmountSize] so no digit is ever cut off.
 */
@Composable
internal fun rememberFittingFontSize(text: AnnotatedString, style: TextStyle, maxWidthPx: Int): TextUnit {
    val measurer = rememberTextMeasurer()
    return remember(text, style, maxWidthPx) {
        fun fits(size: Float) = measurer.measure(
            text = text,
            style = style.copy(fontSize = size.sp),
            maxLines = 1,
            softWrap = false,
            constraints = Constraints()
        ).size.width <= maxWidthPx

        var size = style.fontSize.value
        while (size > LastResortAmountSize.value && !fits(size)) {
            size = maxOf(LastResortAmountSize.value, size - ShrinkStep.value)
        }
        size.sp
    }
}

/**
 * The balance at the top of Home: a label, the amount in large bold numbers, and an optional
 * one-line summary. The amount always stays on one line and shrinks to fit, never below 40sp.
 * [amount] is unsigned; [isNegative] adds the minus sign before the symbol.
 */
@Composable
fun HeroAmount(
    label: String,
    currencySymbol: String,
    amount: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    isNegative: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = DesignTokens.ScreenEdge, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = label, style = FundCircleType.heroLabel, color = colors.onSurfaceVariant)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            // A negative balance reads "−৳500": the minus sign comes before the symbol.
            val unsigned = amountText(currencySymbol, amount, colors.onSurface)
            val text = if (isNegative) AnnotatedString(MINUS_SIGN) + unsigned else unsigned
            val size = rememberFittingFontSize(text, FundCircleType.balance, constraints.maxWidth)
            Text(
                text = text,
                style = FundCircleType.balance.copy(fontSize = size),
                color = colors.onSurface,
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center,
                // Lay out across the full width: at exactly its measured width, the negative letter
                // spacing made the line breaker wrap the amount on a real phone and hide digits.
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (summary != null) {
            Text(text = summary, style = FundCircleType.heroLabel, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}
