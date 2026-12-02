package com.fundcircle.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fundcircle.app.R
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleTheme
import kotlinx.coroutines.delay

const val LOADING_PLACEHOLDER_TAG = "loading_placeholder"

/** How long a screen stays empty before the placeholder shows; most loads finish sooner. */
const val LOADING_PLACEHOLDER_DELAY_MS = 500L

/**
 * A quiet stand-in while a screen loads (spec 10): nothing for the first half second, then a panel of
 * [rows] blank lines in the avatar grey. No spinner, no text on screen; TalkBack hears "Loading" when it shows.
 */
@Composable
fun LoadingPlaceholder(modifier: Modifier = Modifier, rows: Int = 3) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(LOADING_PLACEHOLDER_DELAY_MS)
        shown = true
    }

    val loading = stringResource(R.string.common_loading)
    val line = FundCircleTheme.colors.avatar.copy(alpha = 0.6f)
    // The node is there from the start, silent, and given a 1dp height so it is in what TalkBack
    // receives (zero-size nodes are left out). Gaining "Loading" after the delay is then a change to a
    // node TalkBack already knows, which the live region announces. Nothing is drawn until then.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 1.dp)
            .testTag(LOADING_PLACEHOLDER_TAG)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                if (shown) contentDescription = loading
            }
    ) {
        if (shown) {
            Panel(modifier = Modifier.padding(top = 8.dp)) {
                repeat(rows) { index ->
                    Box(
                        Modifier
                            .padding(horizontal = DesignTokens.RowPaddingHorizontal, vertical = DesignTokens.PlaceholderLinePadding)
                            .fillMaxWidth(if (index % 2 == 0) 0.7f else 0.5f)
                            .height(DesignTokens.PlaceholderLineHeight)
                            .background(line, RoundedCornerShape(DesignTokens.PlaceholderLineRadius))
                    )
                }
            }
        }
    }
}
