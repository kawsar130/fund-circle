package com.fundcircle.app.presentation.screens.ledger

import android.content.Intent
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.layout.imePadding
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fundcircle.app.R
import com.fundcircle.app.presentation.common.asText
import com.fundcircle.app.presentation.common.toEntryRowContent
import com.fundcircle.app.presentation.components.Chip
import com.fundcircle.app.presentation.components.ChipRow
import com.fundcircle.app.presentation.components.EmptyState
import com.fundcircle.app.presentation.components.EntryRow
import com.fundcircle.app.presentation.components.FloatingPrimaryButton
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.PanelLabel
import com.fundcircle.app.presentation.components.RoundIconButton
import com.fundcircle.app.presentation.components.ScreenTitle
import com.fundcircle.app.presentation.components.StatusLine
import com.fundcircle.app.presentation.components.TopBar
import com.fundcircle.app.presentation.components.TopBarTextAction
import com.fundcircle.app.presentation.screens.dashboard.HomeLayout
import com.fundcircle.app.presentation.screens.transaction.RecordTransactionSheet
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType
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
    val context = LocalContext.current
    var addEntryFundId by rememberSaveable { mutableStateOf<String?>(null) }
    val shareTitle = stringResource(R.string.export_share_title)

    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onAction(LedgerUiAction.ReturnedToActivity) }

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
        )
    }

    addEntryFundId?.let { fundId ->
        RecordTransactionSheet(fundId = fundId, onDismiss = { addEntryFundId = null })
    }
}

/** Activity (spec 6.4): every entry, newest first, grouped by month. */
@Composable
fun TransactionsLedgerScreen(
    state: LedgerUiState,
    onAction: (LedgerUiAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val showsFloatingAddEntry = state.canAddEntries && state.hasAnyEntries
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
                SearchBar(query = state.searchQuery, onAction = onAction)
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
                            onClick = { onAction(LedgerUiAction.OpenExport) }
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
        ExportSheet(state = export, pickableMonths = state.pickableMonths, onAction = onAction)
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
        state.isLoading -> Unit // Quiet: nothing until the entries arrive (spec 10).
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
    item(key = "$key-panel") {
        Panel(modifier = Modifier.animateItem()) {
            month.entries.forEachIndexed { index, item ->
                val content = item.toEntryRowContent(state.currency, state.selfEmail, state.now)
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
        }
        Spacer(Modifier.height(4.dp))
    }
}

/** The top bar while searching: a field and "Cancel". */
@Composable
private fun SearchBar(query: String, onAction: (LedgerUiAction) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val searchName = stringResource(R.string.activity_search_cd)
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(start = DesignTokens.ScreenEdge, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .height(DesignTokens.MinTouchTarget)
                .clip(CircleShape)
                .background(colors.surface)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Outlined.Search, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(stringResource(R.string.activity_search_placeholder), style = FundCircleType.fieldText, color = colors.outline)
                }
                BasicTextField(
                    value = query,
                    onValueChange = { onAction(LedgerUiAction.UpdateSearchQuery(it)) },
                    singleLine = true,
                    textStyle = FundCircleType.fieldText.copy(color = colors.onSurface),
                    cursorBrush = SolidColor(colors.onSurface),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    // The list already filters as you type; the Search key only puts the keyboard away.
                    keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .semantics { contentDescription = searchName }
                )
            }
        }
        TopBarTextAction(text = stringResource(R.string.activity_search_cancel), onClick = { onAction(LedgerUiAction.ToggleSearch) })
    }
}
