package com.fundcircle.app.presentation.screens.activity

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fundcircle.app.R
import com.fundcircle.app.presentation.components.CheckRow
import com.fundcircle.app.presentation.components.ChipRow
import com.fundcircle.app.presentation.components.FieldRow
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.PanelLabel
import com.fundcircle.app.presentation.components.PrimaryButton
import com.fundcircle.app.presentation.components.RoundIconButton
import com.fundcircle.app.presentation.components.SheetBar
import com.fundcircle.app.presentation.components.SheetBarsFollowTheme
import com.fundcircle.app.presentation.components.TopBarTextAction
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType
import java.time.YearMonth

/** The test tag of the line under Export that says why it is off; it is there, empty, while Export is on. */
internal const val EXPORT_LINE_TAG = "exportLine"

internal object Export {
    enum class HideRequest { BackToChoices, Close, Stay }

    /**
     * What Back, a tap outside or a swipe does: on the month page it goes back to the choices; on the
     * choices it closes the sheet, unless the file is being made.
     */
    fun onHideRequest(state: ExportSheetState): HideRequest = when {
        state.isPickingMonth -> HideRequest.BackToChoices
        state.isExporting -> HideRequest.Stay
        else -> HideRequest.Close
    }
}

/**
 * The Export sheet (spec 6.4): what to export, a period for Monthly summary only, and "Export CSV",
 * which uses the on-device generator and the share sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(
    state: ExportSheetState,
    pickableMonths: List<YearMonth>,
    onAction: (ActivityUiAction) -> Unit,
    canExport: Boolean = true,
    loadFailed: Boolean = false
) {
    val currentState by rememberUpdatedState(state)
    val currentOnAction by rememberUpdatedState(onAction)
    ModalBottomSheet(
        // Reached only after confirmValueChange allowed the sheet to hide.
        onDismissRequest = { onAction(ActivityUiAction.DismissExport) },
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { target ->
                if (target != SheetValue.Hidden) {
                    true
                } else {
                    when (Export.onHideRequest(currentState)) {
                        Export.HideRequest.BackToChoices -> { currentOnAction(ActivityUiAction.StopPickingMonth); false }
                        Export.HideRequest.Close -> true
                        // While the file is being made the sheet stays: hiding it then would leave its window behind.
                        Export.HideRequest.Stay -> false
                    }
                }
            }
        ),
        shape = DesignTokens.SheetShape,
        containerColor = MaterialTheme.colorScheme.background,
        // The sheet's own Back hides it without asking confirmValueChange, which would leave a hidden
        // sheet behind mid-export and close the month page outright. The content's BackHandler decides instead.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false)
    ) {
        SheetBarsFollowTheme()
        ExportSheetContent(state = state, pickableMonths = pickableMonths, onAction = onAction, canExport = canExport, loadFailed = loadFailed)
    }
}

/** The sheet's content: the choices, or the month page. Back follows [Export.onHideRequest]. */
@Composable
internal fun ExportSheetContent(
    state: ExportSheetState,
    pickableMonths: List<YearMonth>,
    onAction: (ActivityUiAction) -> Unit,
    canExport: Boolean = true,
    loadFailed: Boolean = false
) {
    BackHandler {
        when (Export.onHideRequest(state)) {
            Export.HideRequest.BackToChoices -> onAction(ActivityUiAction.StopPickingMonth)
            Export.HideRequest.Close -> onAction(ActivityUiAction.DismissExport)
            Export.HideRequest.Stay -> Unit
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        if (state.isPickingMonth) {
            MonthPicker(state = state, months = pickableMonths, onAction = onAction)
        } else {
            ExportChoicesContent(state = state, pickableMonths = pickableMonths, onAction = onAction, canExport = canExport, loadFailed = loadFailed)
        }
    }
}

@Composable
private fun ExportChoicesContent(
    state: ExportSheetState,
    pickableMonths: List<YearMonth>,
    onAction: (ActivityUiAction) -> Unit,
    canExport: Boolean,
    loadFailed: Boolean
) {
    SheetBar(title = stringResource(R.string.export_title))
    PanelLabel(text = stringResource(R.string.export_what))
    Panel {
        ExportChoices.types.forEachIndexed { index, type ->
            CheckRow(
                text = stringResource(ExportChoices.label(type)),
                selected = state.type == type,
                showDivider = index > 0,
                onClick = { onAction(ActivityUiAction.SelectExportType(type)) }
            )
        }
    }

    if (state.showsPeriod) {
        PanelLabel(text = stringResource(R.string.export_period), modifier = Modifier.padding(top = 12.dp))
        val period = state.period
        ChipRow(
            options = listOf(
                stringResource(R.string.export_period_this_month),
                stringResource(R.string.export_period_pick),
                stringResource(R.string.export_period_all_time)
            ),
            selectedIndex = when (period) {
                ExportPeriod.ThisMonth -> 0
                is ExportPeriod.PickedMonth -> 1
                ExportPeriod.AllTime -> 2
            },
            onSelect = { index ->
                val chosen = when (index) {
                    0 -> ExportPeriod.ThisMonth
                    // Default to last month: picking this month would be the same as "This month".
                    1 -> (period as? ExportPeriod.PickedMonth)
                        ?: ExportPeriod.PickedMonth(pickableMonths.getOrNull(1) ?: pickableMonths.firstOrNull() ?: YearMonth.now())
                    else -> ExportPeriod.AllTime
                }
                if (chosen != period) onAction(ActivityUiAction.SelectExportPeriod(chosen))
            }
        )
        if (period is ExportPeriod.PickedMonth) {
            Panel(modifier = Modifier.padding(top = 12.dp)) {
                FieldRow(
                    label = stringResource(R.string.export_month),
                    value = ExportChoices.monthLabel(period.month, LocalConfiguration.current.locales[0]),
                    onClick = { onAction(ActivityUiAction.StartPickingMonth) }
                )
            }
        }
    }

    state.error?.let { error ->
        Text(
            text = error.asString(),
            style = FundCircleType.rowDetail,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier
                .padding(start = DesignTokens.PanelLabelStart, end = DesignTokens.ScreenEdge, top = 16.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
    }
    PrimaryButton(
        text = stringResource(R.string.export_button),
        onClick = { onAction(ActivityUiAction.Export) },
        enabled = canExport && !state.isExporting,
        modifier = Modifier.padding(start = DesignTokens.ScreenEdge, end = DesignTokens.ScreenEdge, top = 24.dp)
    )
    // Why the button is off, so it never sits disabled without a reason or a way forward. The node is
    // there, empty, at 1dp while Export is on, so the words arriving are read out.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 1.dp)
            .testTag(EXPORT_LINE_TAG)
            .semantics(mergeDescendants = !canExport) { liveRegion = LiveRegionMode.Polite }
            .padding(start = DesignTokens.PanelLabelStart, end = DesignTokens.ScreenEdge),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!canExport) {
            Text(
                text = stringResource(if (loadFailed) R.string.export_load_failed else R.string.export_waiting),
                style = FundCircleType.rowDetail,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).padding(top = 12.dp)
            )
            if (loadFailed) {
                TopBarTextAction(
                    text = stringResource(R.string.common_try_again),
                    onClick = { onAction(ActivityUiAction.Retry) },
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun MonthPicker(state: ExportSheetState, months: List<YearMonth>, onAction: (ActivityUiAction) -> Unit) {
    SheetBar(
        title = stringResource(R.string.export_period_pick),
        leading = {
            RoundIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.common_back),
                onClick = { onAction(ActivityUiAction.StopPickingMonth) }
            )
        }
    )
    val picked = (state.period as? ExportPeriod.PickedMonth)?.month
    Panel {
        months.forEachIndexed { index, month ->
            CheckRow(
                text = ExportChoices.monthLabel(month, LocalConfiguration.current.locales[0]),
                selected = month == picked,
                showDivider = index > 0,
                onClick = { onAction(ActivityUiAction.SelectExportPeriod(ExportPeriod.PickedMonth(month))) }
            )
        }
    }
}
