package com.fundcircle.app.presentation.screens.ledger

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fundcircle.app.R
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.presentation.common.asText
import com.fundcircle.app.presentation.common.asUiText
import com.fundcircle.app.presentation.common.toEntryRowContent
import com.fundcircle.app.presentation.components.Chip
import com.fundcircle.app.presentation.components.ChipRow
import com.fundcircle.app.presentation.components.EmptyState
import com.fundcircle.app.presentation.components.EntryRow
import com.fundcircle.app.presentation.components.FloatingPrimaryButton
import com.fundcircle.app.presentation.components.LoadingPlaceholder
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.PanelLabel
import com.fundcircle.app.presentation.components.PanelSegment
import com.fundcircle.app.presentation.components.RoundIconButton
import com.fundcircle.app.presentation.components.ScreenTitle
import com.fundcircle.app.presentation.components.SearchField
import com.fundcircle.app.presentation.components.SegmentPosition
import com.fundcircle.app.presentation.components.StatusLine
import com.fundcircle.app.presentation.components.TopBar
import com.fundcircle.app.presentation.screens.dashboard.HomeLayout
import com.fundcircle.app.presentation.screens.dashboard.animatedSnackbarLift
import com.fundcircle.app.presentation.screens.transaction.RecordTransactionSheet
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun TransactionsLedgerRoute(
    onNavigateBack: () -> Unit,
    onNavigateToEntry: (fundId: String, txId: String, isExpense: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LedgerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var addEntryFundId by rememberSaveable { mutableStateOf<String?>(null) }
    val shareTitle = stringResource(R.string.export_share_title)

    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onAction(LedgerUiAction.ReturnedToActivity) }
    // Search matches the method and category names as shown, in the app's language.
    LaunchedEffect(Unit) {
        viewModel.onAction(
            LedgerUiAction.SetSearchLabels(
                SearchLabels(
                    methods = PaymentMethod.entries.associateWith { it.asUiText().asString(context) },
                    categories = ExpenseCategory.entries.associateWith { it.asUiText().asString(context) }
                )
            )
        )
    }

    LaunchedEffect(viewModel.uiEffect) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is LedgerUiEffect.NavigateToEntry -> onNavigateToEntry(effect.fundId, effect.txId, effect.isExpense)
                is LedgerUiEffect.OpenAddEntry -> addEntryFundId = effect.fundId
                is LedgerUiEffect.ShareCsv -> {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_STREAM, effect.fileUri)
                        putExtra(Intent.EXTRA_SUBJECT, effect.fileName)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(
                        Intent.createChooser(send, shareTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
                is LedgerUiEffect.ShowSnackbar -> snackbarHostState.showSnackbar(effect.message.asString(context))
                LedgerUiEffect.NavigateBack -> onNavigateBack()
            }
        }
    }
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { message ->
            snackbarHostState.showSnackbar(message.asString(context))
            viewModel.onAction(LedgerUiAction.DismissError)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        TransactionsLedgerScreen(state = state, onAction = viewModel::onAction)
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                // Above the floating button, so a "Saved" message never hides it.
                .padding(bottom = animatedSnackbarLift(state.showsFloatingAddEntry))
        )
    }

    addEntryFundId?.let { fundId ->
        RecordTransactionSheet(
            fundId = fundId,
            onDismiss = { addEntryFundId = null },
            onSaved = { message -> scope.launch { snackbarHostState.showSnackbar(message.asString(context)) } }
        )
    }
}

/** Activity (spec 6.4): every entry, newest first, grouped by month. */
@Composable
fun TransactionsLedgerScreen(
    state: LedgerUiState,
    onAction: (LedgerUiAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val showsFloatingAddEntry = state.showsFloatingAddEntry
    // Back while searching closes the search: one level up (spec 5).
    BackHandler(enabled = state.isSearchActive) { onAction(LedgerUiAction.ToggleSearch) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // The top bar stays put; the list scrolls under it, never under the status bar.
        Column(Modifier.fillMaxSize()) {
            if (state.isSearchActive) {
                SearchField(
                    query = state.searchQuery,
                    onQueryChange = { onAction(LedgerUiAction.UpdateSearchQuery(it)) },
                    onCancel = { onAction(LedgerUiAction.ToggleSearch) }
                )
            } else {
                TopBar(
                    modifier = Modifier.background(MaterialTheme.colorScheme.background),
                    navigation = {
                        RoundIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            onClick = { onAction(LedgerUiAction.NavigateBack) }
                        )
                    },
                    actions = {
                        RoundIconButton(
                            icon = Icons.Outlined.Search,
                            contentDescription = stringResource(R.string.activity_search_cd),
                            onClick = { onAction(LedgerUiAction.ToggleSearch) }
                        )
                        RoundIconButton(
                            icon = Icons.Outlined.IosShare,
                            contentDescription = stringResource(R.string.activity_export_cd),
                            onClick = { onAction(LedgerUiAction.OpenExport) },
                            enabled = state.canExport
                        )
                    }
                )
            }
            LazyColumn(
                // The keyboard never covers the last results while searching.
                modifier = Modifier.weight(1f).fillMaxWidth().imePadding(),
                contentPadding = PaddingValues(
                    bottom = HomeLayout.listBottomPadding(
                        navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                        showsFloatingButton = showsFloatingAddEntry
                    )
                )
            ) {
                activityContent(state, onAction)
            }
        }

        if (showsFloatingAddEntry) {
            FloatingPrimaryButton(
                text = stringResource(R.string.home_add_entry),
                icon = Icons.Outlined.Add,
                onClick = { onAction(LedgerUiAction.AddEntry) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = HomeLayout.FloatingButtonGap)
            )
        }
    }

    if (state.showFilters) {
        FiltersSheet(filters = state.filters, onAction = onAction)
    }
    state.export?.let { export ->
        ExportSheet(state = export, pickableMonths = state.pickableMonths, onAction = onAction, canExport = state.canExport)
    }
}

private fun LazyListScope.activityContent(state: LedgerUiState, onAction: (LedgerUiAction) -> Unit) {
    if (!state.isSearchActive) {
        item(key = "title") { ScreenTitle(text = stringResource(R.string.activity_title), modifier = Modifier.animateItem()) }
    }
    item(key = "chips") {
        val kinds = ActivityKind.entries
        ChipRow(
            options = listOf(
                stringResource(R.string.activity_chip_all),
                stringResource(R.string.activity_chip_money_in),
                stringResource(R.string.activity_chip_money_out)
            ),
            selectedIndex = kinds.indexOf(state.kind),
            onSelect = { onAction(LedgerUiAction.SelectKind(kinds[it])) },
            modifier = Modifier
                .animateItem()
                .horizontalScroll(rememberScrollState())
                .padding(top = if (state.isSearchActive) 8.dp else 0.dp, bottom = 4.dp),
            trailing = {
                Chip(
                    text = stringResource(R.string.activity_chip_filters),
                    selected = state.filters.isAnyOn,
                    onClick = { onAction(LedgerUiAction.OpenFilters) }
                )
            }
        )
    }
    if (state.isOffline || state.isLocked) {
        item(key = "status") {
            Column(
                modifier = Modifier.animateItem().fillMaxWidth().padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (state.isOffline) StatusLine(icon = Icons.Outlined.CloudOff, text = stringResource(R.string.home_offline))
                if (state.isLocked) StatusLine(icon = Icons.Outlined.Lock, text = stringResource(R.string.home_locked))
            }
        }
    }
    when {
        state.isLoading -> item(key = "loading") { LoadingPlaceholder(Modifier.animateItem()) } // Quiet loading (spec 10).
        state.loadError != null && !state.hasAnyEntries -> item(key = "error") {
            EmptyState(
                title = stringResource(R.string.activity_error_title),
                message = state.loadError.asString(),
                actionLabel = stringResource(R.string.home_retry),
                onAction = { onAction(LedgerUiAction.Retry) },
                modifier = Modifier.animateItem()
            )
        }
        !state.hasAnyEntries -> item(key = "empty") {
            EmptyState(
                title = stringResource(R.string.home_empty_title),
                message = stringResource(
                    when {
                        state.isLocked -> R.string.home_empty_message_locked
                        state.isAdmin -> R.string.home_empty_message_admin
                        else -> R.string.home_empty_message_member
                    }
                ),
                actionLabel = if (state.canAddEntries) stringResource(R.string.home_empty_action) else null,
                onAction = { onAction(LedgerUiAction.AddEntry) },
                modifier = Modifier.animateItem()
            )
        }
        state.months.isEmpty() && !state.isFiltering -> item(key = "none_of_kind") {
            // Only a chip narrows the list: say what is missing; there is nothing to clear.
            val moneyIn = state.kind == ActivityKind.MONEY_IN
            EmptyState(
                title = stringResource(if (moneyIn) R.string.activity_none_in_title else R.string.activity_none_out_title),
                message = stringResource(if (moneyIn) R.string.activity_none_in_message else R.string.activity_none_out_message),
                modifier = Modifier.animateItem()
            )
        }
        state.months.isEmpty() -> item(key = "no_results") {
            EmptyState(
                title = stringResource(R.string.activity_no_results_title),
                message = stringResource(R.string.activity_no_results_message),
                actionLabel = stringResource(R.string.activity_clear_filters),
                onAction = { onAction(LedgerUiAction.ClearFilters) },
                modifier = Modifier.animateItem()
            )
        }
        else -> state.months.forEach { month -> monthItems(month, state, onAction) }
    }
}

private fun LazyListScope.monthItems(month: ActivityMonth, state: LedgerUiState, onAction: (LedgerUiAction) -> Unit) {
    val key = "month-${month.year}-${month.month}"
    item(key = "$key-label") {
        PanelLabel(
            text = ActivityList.monthLabel(month, Locale.getDefault()),
            trailing = ActivityList.monthTotals(month, state.currency).takeIf { it.isNotEmpty() },
            modifier = Modifier.animateItem()
        )
    }
    // Each entry is its own item, so a single row slides in or out when a filter or a new entry
    // changes the list; the segments together look like one panel per month.
    month.entries.forEachIndexed { index, item ->
        item(key = "$key-${item.id}") {
            val content = item.toEntryRowContent(state.currency, state.selfEmail, state.now)
            val position = SegmentPosition.of(index, month.entries.size)
            Column(Modifier.animateItem()) {
                PanelSegment(position = position) {
                    EntryRow(
                        title = content.title.asString(),
                        detail = content.detail.asText(),
                        amount = content.amount,
                        direction = content.direction,
                        leading = content.leading,
                        isReversed = content.isReversed,
                        isPendingSync = content.isPendingSync,
                        showDivider = index > 0,
                        onClick = { onAction(LedgerUiAction.OpenEntry(item.id, item.isExpense)) }
                    )
                }
                if (position == SegmentPosition.LAST || position == SegmentPosition.ONLY) Spacer(Modifier.height(4.dp))
            }
        }
    }
}
