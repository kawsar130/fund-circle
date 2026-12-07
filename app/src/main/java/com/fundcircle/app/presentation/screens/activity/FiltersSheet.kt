package com.fundcircle.app.presentation.screens.activity

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fundcircle.app.R
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.presentation.common.asUiText
import com.fundcircle.app.presentation.components.Chip
import com.fundcircle.app.presentation.components.FieldRow
import com.fundcircle.app.presentation.components.LinkRow
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.PanelLabel
import com.fundcircle.app.presentation.components.SheetBar
import com.fundcircle.app.presentation.components.SheetBarsFollowTheme
import com.fundcircle.app.presentation.components.TopBarTextAction
import com.fundcircle.app.presentation.theme.DesignTokens

/**
 * The Filters sheet (spec 6.4): date and method apply to deposits and expenses alike; category to
 * expenses only, and choosing one switches the list to Money out. Each choice applies at once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FiltersSheet(filters: ActivityFilters, onAction: (ActivityUiAction) -> Unit) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = { onAction(ActivityUiAction.CloseFilters) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = DesignTokens.SheetShape,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        SheetBarsFollowTheme()
        FiltersContent(filters = filters, onAction = onAction, onPickDates = { showDatePicker = true })
    }
    if (showDatePicker) {
        ActivityDateRangePickerDialog(
            initialRange = filters.dateRange,
            onApply = { range ->
                onAction(ActivityUiAction.FilterByDateRange(range))
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FiltersContent(filters: ActivityFilters, onAction: (ActivityUiAction) -> Unit, onPickDates: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        SheetBar(
            title = stringResource(R.string.filters_title),
            trailing = { TopBarTextAction(text = stringResource(R.string.filters_done), onClick = { onAction(ActivityUiAction.CloseFilters) }) }
        )
        Panel {
            FieldRow(label = stringResource(R.string.filters_date), value = dateText(filters.dateRange), onClick = onPickDates)
        }

        PanelLabel(text = stringResource(R.string.filters_method), modifier = Modifier.padding(top = 12.dp))
        ChipFlow {
            Chip(stringResource(R.string.filters_any), selected = filters.method == null, onClick = { onAction(ActivityUiAction.FilterByPaymentMethod(null)) })
            PaymentMethod.entries.forEach { method ->
                Chip(
                    text = method.asUiText().asString(),
                    selected = filters.method == method,
                    onClick = { onAction(ActivityUiAction.FilterByPaymentMethod(method)) }
                )
            }
        }

        PanelLabel(text = stringResource(R.string.filters_category), modifier = Modifier.padding(top = 12.dp))
        ChipFlow {
            Chip(stringResource(R.string.filters_any), selected = filters.category == null, onClick = { onAction(ActivityUiAction.FilterByCategory(null)) })
            ExpenseCategory.entries.forEach { category ->
                Chip(
                    text = category.asUiText().asString(),
                    selected = filters.category == category,
                    onClick = { onAction(ActivityUiAction.FilterByCategory(category)) }
                )
            }
        }

        if (filters.isAnyOn) {
            Panel(modifier = Modifier.padding(top = 20.dp)) {
                LinkRow(text = stringResource(R.string.activity_clear_filters), onClick = { onAction(ActivityUiAction.ClearFilters) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipFlow(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = DesignTokens.PanelInset),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) { content() }
}

@Composable
private fun dateText(range: ActivityDateRange?): String = when {
    range == null -> stringResource(R.string.filters_date_any)
    range.isSingleDay -> formatPickerDay(range.startUtcDay)
    else -> stringResource(R.string.filters_date_range, formatPickerDay(range.startUtcDay), formatPickerDay(range.endUtcDay))
}
