package com.fundcircle.app.presentation.screens.ledger

import androidx.compose.runtime.Composable
import java.time.YearMonth

/** The Export sheet (spec 6.4). Built in the next task. */
@Composable
fun ExportSheet(state: ExportSheetState, pickableMonths: List<YearMonth>, onAction: (LedgerUiAction) -> Unit) = Unit
