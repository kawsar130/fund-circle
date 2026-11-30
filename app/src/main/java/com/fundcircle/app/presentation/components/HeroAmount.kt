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
import androidx.compose.ui.text.style.TextDecoration
import com.fundcircle.app.presentation.common.MoneyDirection
import com.fundcircle.app.presentation.theme.FundCircleTheme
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

private const val PLUS_SIGN = "+"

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
 * A large amount with an optional label above and a one-line summary below: the balance on Home,
 * the amount on Entry. The amount always stays on one line and shrinks to fit, never below 40sp.
 * [amount] is unsigned. [isNegative] adds the minus sign before the symbol; [direction] instead
 * signs it "+" (money in, in the money-in colour) or "−" (money out). [isStruckThrough] draws a
 * reversed entry's amount in Ink 2, struck through.
 */
@Composable
fun HeroAmount(
    label: String?,
    currencySymbol: String,
    amount: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    isNegative: Boolean = false,
    direction: MoneyDirection? = null,
    isStruckThrough: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val amountColor = when {
        isStruckThrough -> colors.onSurfaceVariant
        direction == MoneyDirection.In -> FundCircleTheme.colors.moneyIn
        else -> colors.onSurface
    }
    val sign = when {
        direction == MoneyDirection.In -> PLUS_SIGN
        direction == MoneyDirection.Out || isNegative -> MINUS_SIGN
        else -> ""
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = DesignTokens.ScreenEdge, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (label != null) {
            Text(text = label, style = FundCircleType.heroLabel, color = colors.onSurfaceVariant)
        }
        BoxWithConstraints(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            // A signed amount reads "−৳500" or "+৳5,000": the sign comes before the symbol.
            val text = AnnotatedString(sign) + amountText(currencySymbol, amount, amountColor)
            val style = FundCircleType.balance.copy(textDecoration = if (isStruckThrough) TextDecoration.LineThrough else null)
            val size = rememberFittingFontSize(text, style, constraints.maxWidth)
            Text(
                text = text,
                style = style.copy(fontSize = size),
                color = amountColor,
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
