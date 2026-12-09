package com.fundcircle.app.presentation.screens.entry

import android.content.ClipData
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fundcircle.app.R
import com.fundcircle.app.core.common.AmountFormatter
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.presentation.common.CollectEffects
import com.fundcircle.app.presentation.components.EmptyState
import com.fundcircle.app.presentation.components.FieldRow
import com.fundcircle.app.presentation.components.HeroAmount
import com.fundcircle.app.presentation.components.LinkRow
import com.fundcircle.app.presentation.components.LoadingPlaceholder
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.PanelLabel
import com.fundcircle.app.presentation.components.RoundIconButton
import com.fundcircle.app.presentation.components.ScreenWithSnackbar
import com.fundcircle.app.presentation.components.StatusLine
import com.fundcircle.app.presentation.components.TopBar
import com.fundcircle.app.presentation.components.rememberScreenMessages
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType
import kotlinx.coroutines.launch

@Composable
fun EntryRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: EntryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messages = rememberScreenMessages()

    CollectEffects(viewModel.uiEffect) { effect ->
        when (effect) {
            EntryUiEffect.NavigateBack -> onNavigateBack()
            // A failed load can offer Try again.
            is EntryUiEffect.ShowSnackbar -> messages.show(
                message = effect.message,
                action = if (effect.retry) UiText.StringResource(R.string.common_try_again) else null,
                onAction = { viewModel.onAction(EntryUiAction.Retry) }
            )
        }
    }

    ScreenWithSnackbar(messages = messages, modifier = modifier) {
        EntryScreen(state = state, onAction = viewModel::onAction)
    }
}

/** Entry (spec 6.5): the amount, its facts, and for the admin a quiet way to reverse it. */
@Composable
fun EntryScreen(
    state: EntryUiState,
    onAction: (EntryUiAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val facts = state.facts
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopBar(
            modifier = Modifier.background(MaterialTheme.colorScheme.background),
            navigation = {
                RoundIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.common_back),
                    onClick = { onAction(EntryUiAction.ClickBack) }
                )
            }
        )
        when {
            facts != null -> EntryContent(state, facts, onAction, Modifier.weight(1f))
            state.loadProblem == EntryLoadProblem.FAILED -> EmptyState(
                title = stringResource(R.string.entry_error_load_title),
                message = stringResource(R.string.error_check_connection),
                actionLabel = stringResource(R.string.common_try_again),
                onAction = { onAction(EntryUiAction.Retry) },
                modifier = Modifier.padding(top = 48.dp)
            )
            state.loadProblem != null -> EmptyState(
                title = stringResource(R.string.entry_unavailable_title),
                message = stringResource(
                    if (state.loadProblem == EntryLoadProblem.NOT_ALLOWED) R.string.error_not_authorized else R.string.entry_error_not_found
                ),
                modifier = Modifier.padding(top = 48.dp)
            )
            else -> LoadingPlaceholder() // Quiet loading (spec 10).
        }
    }

    if (state.showReverseSheet) {
        ReverseEntrySheet(
            isReversing = state.isReversing,
            error = state.reverseError,
            onConfirm = { onAction(EntryUiAction.ConfirmReversal(it)) },
            onDismiss = { onAction(EntryUiAction.DismissReverseSheet) }
        )
    }
}

@Composable
private fun EntryContent(
    state: EntryUiState,
    facts: EntryFactsContent,
    onAction: (EntryUiAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 32.dp)
    ) {
        HeroAmount(
            label = null,
            currencySymbol = state.currency.symbol,
            amount = AmountFormatter.format(state.originalAmount),
            summary = facts.summary.asString(),
            direction = facts.direction,
            isStruckThrough = facts.isReversed,
            modifier = Modifier.padding(top = 18.dp)
        )
        if (facts.isPendingSync || state.isOffline) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (facts.isPendingSync) StatusLine(icon = Icons.Outlined.Schedule, text = stringResource(R.string.entry_row_waiting_to_sync))
                if (state.isOffline) StatusLine(icon = Icons.Outlined.CloudOff, text = stringResource(R.string.common_offline))
            }
        }

        Panel(modifier = Modifier.padding(top = 24.dp)) {
            facts.facts.forEachIndexed { index, fact ->
                FieldRow(label = stringResource(fact.label), value = fact.value.asString(), showDivider = index > 0)
            }
            EntryIdRow(id = facts.entryId, onCopied = { onAction(EntryUiAction.CopiedEntryId) })
        }

        if (facts.reversal.isNotEmpty()) {
            PanelLabel(text = stringResource(R.string.entry_row_reversed), modifier = Modifier.padding(top = 12.dp))
            Panel {
                facts.reversal.forEachIndexed { index, fact ->
                    FieldRow(label = stringResource(fact.label), value = fact.value.asString(), showDivider = index > 0)
                }
            }
        }

        if (state.canReverse) {
            Panel(modifier = Modifier.padding(top = 24.dp)) {
                LinkRow(
                    text = stringResource(R.string.reverse_entry),
                    onClick = { onAction(EntryUiAction.OpenReverseSheet) },
                    isDanger = true
                )
            }
        }
    }
}

/** The last fact: the entry's ID in Ink 2, and a button that copies it. */
@Composable
private fun EntryIdRow(id: String, onCopied: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    val clipLabel = stringResource(R.string.fact_id)
    Column {
        Box(
            Modifier
                .padding(start = DesignTokens.RowPaddingHorizontal)
                .fillMaxWidth()
                .height(1.dp)
                .background(colors.outlineVariant)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = DesignTokens.MinTouchTarget)
                .padding(start = DesignTokens.RowPaddingHorizontal),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.fact_id), style = FundCircleType.rowTitle, color = colors.onSurface)
            Text(
                text = id,
                style = FundCircleType.rowDetail,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = {
                    scope.launch {
                        clipboard.setClipEntry(ClipData.newPlainText(clipLabel, id).toClipEntry())
                        // Android 13 and later confirm a copy themselves.
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) onCopied()
                    }
                },
                modifier = Modifier.size(DesignTokens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ContentCopy,
                    contentDescription = stringResource(R.string.entry_copy_id_cd),
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
