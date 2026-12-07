package com.fundcircle.app.presentation.screens.activity

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fundcircle.app.R
import com.fundcircle.app.core.common.DateUtils
import com.fundcircle.app.presentation.theme.DesignTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActivityDateRangePickerDialog(
    initialRange: ActivityDateRange?,
    onApply: (ActivityDateRange?) -> Unit,
    onDismiss: () -> Unit
) {
    val pickerState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialRange?.startUtcDay,
        initialSelectedEndDateMillis = initialRange?.endUtcDay,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                DateUtils.isDatePickerDateSelectable(utcTimeMillis)
        }
    )
    val start = pickerState.selectedStartDateMillis
    // A single tapped day counts as a one-day range.
    val end = pickerState.selectedEndDateMillis ?: start

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { if (start != null && end != null) onApply(ActivityDateRange(start, end)) },
                enabled = start != null,
                modifier = Modifier.defaultMinSize(minHeight = DesignTokens.MinTouchTarget)
            ) {
                Text(stringResource(R.string.activity_date_range_apply))
            }
        },
        dismissButton = {
            Row {
                if (initialRange != null) {
                    TextButton(
                        onClick = { onApply(null) },
                        modifier = Modifier.defaultMinSize(minHeight = DesignTokens.MinTouchTarget)
                    ) {
                        Text(stringResource(R.string.activity_date_range_clear))
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minHeight = DesignTokens.MinTouchTarget)
                ) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        }
    ) {
        DateRangePicker(
            state = pickerState,
            title = {
                Text(
                    text = stringResource(R.string.activity_date_range_title),
                    modifier = Modifier.padding(
                        start = DesignTokens.Spacing24,
                        end = DesignTokens.Spacing12,
                        top = DesignTokens.Spacing16
                    )
                )
            },
            showModeToggle = false,
            modifier = Modifier.weight(1f)
        )
    }
}

/** Formats a DateRangePicker value (UTC midnight) as its calendar day, e.g. "3 Nov 2026". */
internal fun formatPickerDay(utcDay: Long): String =
    SimpleDateFormat("d MMM yyyy", Locale.getDefault()).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(utcDay))
