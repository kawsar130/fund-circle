package com.fundcircle.app.presentation.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import kotlinx.coroutines.launch
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fundcircle.app.R
import com.fundcircle.app.core.common.AmountFormatter
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.TransactionItem
import com.fundcircle.app.presentation.common.MoneyText
import com.fundcircle.app.presentation.common.asText
import com.fundcircle.app.presentation.common.toEntryRowContent
import com.fundcircle.app.presentation.components.AvatarStack
import com.fundcircle.app.presentation.components.EmptyState
import com.fundcircle.app.presentation.components.EntryRow
import com.fundcircle.app.presentation.components.FloatingPrimaryButton
import com.fundcircle.app.presentation.components.HeroAmount
import com.fundcircle.app.presentation.components.LinkRow
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.PanelLabel
import com.fundcircle.app.presentation.components.RoundIconButton
import com.fundcircle.app.presentation.components.StatusLine
import com.fundcircle.app.presentation.components.TopBar
import com.fundcircle.app.presentation.screens.transaction.RecordTransactionSheet
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType

@Composable
fun DashboardRoute(
    onNavigateToActivity: (String) -> Unit,
    onNavigateToEntry: (String, String, Boolean) -> Unit,
    onNavigateToMembers: (String) -> Unit,
    onNavigateToSettings: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var addEntryFundId by rememberSaveable { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onAction(DashboardUiAction.ReturnedToHome) }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onAction(DashboardUiAction.LeftHome) }

    LaunchedEffect(viewModel.uiEffect) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is DashboardUiEffect.NavigateToActivity -> onNavigateToActivity(effect.fundId)
                is DashboardUiEffect.NavigateToEntry -> onNavigateToEntry(effect.fundId, effect.txId, effect.isExpense)
                is DashboardUiEffect.NavigateToMembers -> onNavigateToMembers(effect.fundId)
                is DashboardUiEffect.NavigateToSettings -> onNavigateToSettings(effect.fundId)
                is DashboardUiEffect.OpenAddEntry -> addEntryFundId = effect.fundId
                DashboardUiEffect.NavigateBack -> onNavigateBack()
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        DashboardScreen(state = state, onAction = viewModel::onAction)
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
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

/** Home for one circle (spec 6.3): the balance first, then what is new, then earlier entries. */
@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onAction: (DashboardUiAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val circle = state.circle
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // The top bar stays put; the list scrolls under it, never under the status bar.
        Column(Modifier.fillMaxSize()) {
            TopBar(
                modifier = Modifier.background(MaterialTheme.colorScheme.background),
                title = circle?.name,
                navigation = {
                    RoundIconButton(
                        icon = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.home_back_cd),
                        onClick = { onAction(DashboardUiAction.GoBack) }
                    )
                },
                actions = {
                    RoundIconButton(
                        icon = Icons.Outlined.MoreHoriz,
                        contentDescription = stringResource(R.string.home_more_cd),
                        onClick = { onAction(DashboardUiAction.OpenSettings) }
                    )
                }
            )
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(
                    bottom = HomeLayout.listBottomPadding(
                        navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                        showsFloatingButton = state.showsFloatingAddEntry
                    )
                )
            ) {
                when {
                    state.errorMessage != null && circle == null -> item(key = "error") {
                        EmptyState(
                            modifier = Modifier.animateItem(),
                            title = stringResource(R.string.home_error_title),
                            message = state.errorMessage.asString(),
                            actionLabel = stringResource(R.string.home_retry),
                            onAction = { onAction(DashboardUiAction.Refresh) }
                        )
                    }
                    circle == null -> item(key = "loading") {
                        Box(Modifier.animateItem().fillMaxWidth().padding(top = 96.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    else -> homeContent(state, circle, onAction)
                }
            }
        }

        if (state.showsFloatingAddEntry) {
            FloatingPrimaryButton(
                text = stringResource(R.string.home_add_entry),
                icon = Icons.Outlined.Add,
                onClick = { onAction(DashboardUiAction.AddEntry) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = HomeLayout.FloatingButtonGap)
            )
        }
    }
}

private fun LazyListScope.homeContent(state: DashboardUiState, circle: FundCircle, onAction: (DashboardUiAction) -> Unit) {
    item(key = "hero") {
        HeroAmount(
            label = stringResource(R.string.home_balance),
            currencySymbol = circle.currency.symbol,
            amount = AmountFormatter.format(kotlin.math.abs(circle.recordedBalance)),
            isNegative = circle.recordedBalance < 0,
            summary = stringResource(
                R.string.home_summary,
                MoneyText.plain(circle.totalDeposits, circle.currency),
                MoneyText.plain(circle.totalExpenses, circle.currency)
            ),
            modifier = Modifier.animateItem().padding(top = 18.dp)
        )
    }
    if (state.isOffline || circle.isLocked) {
        item(key = "status") { StatusLines(state = state, circle = circle, modifier = Modifier.animateItem()) }
    }
    state.errorMessage?.let { message ->
        item(key = "update_error") {
            UpdateError(message = message.asString(), modifier = Modifier.animateItem()) { onAction(DashboardUiAction.Refresh) }
        }
    }
    state.membersLine?.let { line ->
        item(key = "members") { MembersLineRow(line, Modifier.animateItem()) { onAction(DashboardUiAction.OpenMembers) } }
    }

    val entries = state.entries
    // Exactly one link to Activity, at the end of the last panel.
    val activityLink = if (entries.hasMoreSinceLastVisit) R.string.home_see_all_new else R.string.home_all_activity
    when {
        state.hasNoEntries -> item(key = "empty") {
            EmptyState(
                title = stringResource(R.string.home_empty_title),
                message = stringResource(
                    when {
                        circle.isLocked -> R.string.home_empty_message_locked
                        state.isAdmin -> R.string.home_empty_message_admin
                        else -> R.string.home_empty_message_member
                    }
                ),
                actionLabel = if (state.canAddEntries) stringResource(R.string.home_empty_action) else null,
                onAction = { onAction(DashboardUiAction.AddEntry) },
                modifier = Modifier.animateItem()
            )
        }
        entries.sinceLastVisit.isNotEmpty() && state.lastVisit != null -> {
            item(key = "since_label") {
                PanelLabel(text = SinceLabel.format(state.lastVisit, state.now).asString(), modifier = Modifier.animateItem())
            }
            item(key = "since_panel") {
                EntryPanel(
                    entries = entries.sinceLastVisit,
                    state = state,
                    onAction = onAction,
                    footer = if (entries.earlier.isEmpty()) activityLink else null,
                    modifier = Modifier.animateItem()
                )
            }
            if (entries.earlier.isNotEmpty()) {
                item(key = "earlier_label") { PanelLabel(text = stringResource(R.string.home_earlier), modifier = Modifier.animateItem()) }
                item(key = "earlier_panel") {
                    EntryPanel(entries = entries.earlier, state = state, onAction = onAction, footer = activityLink, modifier = Modifier.animateItem())
                }
            }
        }
        else -> {
            item(key = "recent_label") { PanelLabel(text = stringResource(R.string.home_recent), modifier = Modifier.animateItem()) }
            item(key = "recent_panel") {
                EntryPanel(entries = entries.earlier, state = state, onAction = onAction, footer = activityLink, modifier = Modifier.animateItem())
            }
        }
    }
}

/** A load or update failure while Home already shows data: say so, and offer to try again. */
@Composable
private fun UpdateError(message: String, modifier: Modifier = Modifier, onRetry: () -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StatusLine(icon = Icons.Outlined.ErrorOutline, text = message)
        TextButton(onClick = onRetry, modifier = Modifier.defaultMinSize(minHeight = DesignTokens.MinTouchTarget)) {
            Text(stringResource(R.string.home_retry), style = FundCircleType.label, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** The offline and locked lines under the balance. */
@Composable
private fun StatusLines(state: DashboardUiState, circle: FundCircle, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (state.isOffline) StatusLine(icon = Icons.Outlined.CloudOff, text = stringResource(R.string.home_offline))
        if (circle.isLocked) StatusLine(icon = Icons.Outlined.Lock, text = stringResource(R.string.home_locked))
    }
}

/** Faces and "5 members", one tappable line that opens Members. */
@Composable
private fun MembersLineRow(line: MembersLineContent, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier = modifier.fillMaxWidth().padding(top = 16.dp), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .defaultMinSize(minHeight = DesignTokens.MinTouchTarget)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AvatarStack(initials = line.initials)
            Text(
                text = pluralStringResource(R.plurals.home_members, line.count, line.count),
                style = FundCircleType.label,
                color = MaterialTheme.colorScheme.onSurface
            )
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/** A panel of entry rows, optionally ending with a link to Activity. */
@Composable
private fun EntryPanel(
    entries: List<TransactionItem>,
    state: DashboardUiState,
    onAction: (DashboardUiAction) -> Unit,
    footer: Int?,
    modifier: Modifier = Modifier
) {
    val circle = state.circle ?: return
    Panel(modifier = modifier) {
        entries.forEachIndexed { index, item ->
            val content = item.toEntryRowContent(circle.currency, state.selfEmail, state.now)
            EntryRow(
                title = content.title.asString(),
                detail = content.detail.asText(),
                amount = content.amount,
                direction = content.direction,
                leading = content.leading,
                isReversed = content.isReversed,
                isPendingSync = content.isPendingSync,
                showDivider = index > 0,
                onClick = { onAction(DashboardUiAction.OpenEntry(item.id, item.isExpense)) }
            )
        }
        if (footer != null) {
            LinkRow(
                text = stringResource(footer),
                onClick = { onAction(DashboardUiAction.OpenAllActivity) },
                showDivider = entries.isNotEmpty()
            )
        }
    }
    Spacer(Modifier.height(4.dp))
}
