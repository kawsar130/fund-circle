package com.fundcircle.app.presentation.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable

/** A sheet opens straight to full height or closes: there is no half-open stop. */
private val OpenOrClosed = setOf(SheetValue.Hidden, SheetValue.Expanded)

/**
 * The state of every modal sheet in the app: it starts hidden, opens straight to full height, and moves
 * only where [confirmValueChange] allows (a sheet mid-save refuses to hide, say).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberFullSheetState(confirmValueChange: (SheetValue) -> Boolean = { true }): SheetState =
    rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = OpenOrClosed,
        confirmValueChange = confirmValueChange
    )
