package com.fundcircle.app.presentation.screens.ledger

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel

/** Activity (spec 6.4). Rebuilt in the next task. */
@Composable
fun TransactionsLedgerRoute(
    onNavigateBack: () -> Unit,
    onNavigateToEntry: (fundId: String, txId: String, isExpense: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LedgerViewModel = hiltViewModel()
) {
    TransactionsLedgerScreen(state = LedgerUiState(), onAction = viewModel::onAction, modifier = modifier)
}

@Composable
fun TransactionsLedgerScreen(
    state: LedgerUiState,
    onAction: (LedgerUiAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier)
}
