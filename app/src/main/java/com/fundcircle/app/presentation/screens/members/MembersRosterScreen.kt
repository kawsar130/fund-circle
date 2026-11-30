package com.fundcircle.app.presentation.screens.members

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fundcircle.app.R
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.presentation.common.MoneyText
import com.fundcircle.app.presentation.components.Avatar
import com.fundcircle.app.presentation.components.EmptyState
import com.fundcircle.app.presentation.components.FloatingPrimaryButton
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.PanelLabel
import com.fundcircle.app.presentation.components.RoundIconButton
import com.fundcircle.app.presentation.components.ScreenTitle
import com.fundcircle.app.presentation.components.SearchField
import com.fundcircle.app.presentation.components.StatusLine
import com.fundcircle.app.presentation.components.TopBar
import com.fundcircle.app.presentation.components.topDivider
import com.fundcircle.app.presentation.screens.dashboard.HomeLayout
import com.fundcircle.app.presentation.screens.members.components.AddStakeholderSheet
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType
import kotlinx.coroutines.launch

@Composable
fun MembersRosterRoute(
    fundId: String,
    onNavigateBack: () -> Unit,
    onNavigateToMemberDetail: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MembersRosterViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(fundId) { viewModel.onAction(MembersRosterUiAction.Init(fundId)) }
    LaunchedEffect(viewModel.uiEffect) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is MembersRosterUiEffect.NavigateToMemberDetail -> onNavigateToMemberDetail(effect.fundId, effect.userId)
                MembersRosterUiEffect.NavigateBack -> onNavigateBack()
                is MembersRosterUiEffect.ShowSnackbar -> snackbarHostState.showSnackbar(effect.message.asString(context))
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        MembersRosterScreen(state = state, onAction = viewModel::onAction)
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
        )
    }

    if (state.showAddMemberSheet) {
        AddStakeholderSheet(
            fundId = state.fundId,
            onDismiss = { viewModel.onAction(MembersRosterUiAction.DismissAddMemberSheet) },
            onMemberAdded = { name, memberId ->
                scope.launch { snackbarHostState.showSnackbar(context.getString(R.string.add_member_sheet_success, name, memberId)) }
                viewModel.onAction(MembersRosterUiAction.DismissAddMemberSheet)
            }
        )
    }
}

/** Members (spec 6.8): everyone in the circle, what each has paid in, and who has left. */
@Composable
fun MembersRosterScreen(
    state: MembersRosterUiState,
    onAction: (MembersRosterUiAction) -> Unit,
    modifier: Modifier = Modifier
) {
    // Back while searching closes the search: one level up (spec 5).
    BackHandler(enabled = state.isSearchActive) { onAction(MembersRosterUiAction.SetSearchActive(false)) }
    val showsAddMember = state.canAddMembers && state.loadError == null && !state.isLoading
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(Modifier.fillMaxSize()) {
            if (state.isSearchActive) {
                SearchField(
                    query = state.searchQuery,
                    onQueryChange = { onAction(MembersRosterUiAction.SearchQueryChanged(it)) },
                    onCancel = { onAction(MembersRosterUiAction.SetSearchActive(false)) }
                )
            } else {
                TopBar(
                    modifier = Modifier.background(MaterialTheme.colorScheme.background),
                    navigation = {
                        RoundIconButton(
                            icon = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            onClick = { onAction(MembersRosterUiAction.NavigateBack) }
                        )
                    },
                    actions = {
                        if (state.showSearch) {
                            RoundIconButton(
                                icon = Icons.Outlined.Search,
                                contentDescription = stringResource(R.string.members_search_cd),
                                onClick = { onAction(MembersRosterUiAction.SetSearchActive(true)) }
                            )
                        }
                    }
                )
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth().imePadding(),
                contentPadding = PaddingValues(
                    bottom = HomeLayout.listBottomPadding(
                        navigationBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
                        showsFloatingButton = showsAddMember
                    )
                )
            ) {
                membersContent(state, onAction)
            }
        }

        if (showsAddMember) {
            FloatingPrimaryButton(
                text = stringResource(R.string.members_add),
                icon = Icons.Outlined.PersonAdd,
                onClick = { onAction(MembersRosterUiAction.OpenAddMemberSheet) },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = HomeLayout.FloatingButtonGap)
            )
        }
    }
}

private fun LazyListScope.membersContent(state: MembersRosterUiState, onAction: (MembersRosterUiAction) -> Unit) {
    if (!state.isSearchActive) {
        item(key = "title") { ScreenTitle(text = stringResource(R.string.members_title), modifier = Modifier.animateItem()) }
    }
    if (state.isOffline) {
        item(key = "offline") {
            StatusLine(
                icon = Icons.Outlined.CloudOff,
                text = stringResource(R.string.home_offline),
                modifier = Modifier.animateItem().padding(horizontal = DesignTokens.ScreenEdge, vertical = 4.dp)
            )
        }
    }
    val error = state.loadError
    val content = state.content
    val currency = state.circle?.currency ?: Currency.BDT
    when {
        state.isLoading -> Unit // Quiet while loading (spec 10).
        error != null -> item(key = "error") {
            EmptyState(
                title = error.asString(),
                message = stringResource(R.string.members_error_message),
                actionLabel = stringResource(R.string.home_retry),
                onAction = { onAction(MembersRosterUiAction.Refresh) },
                modifier = Modifier.animateItem().padding(top = 48.dp)
            )
        }
        content.active.isEmpty() && content.noLongerActive.isEmpty() -> item(key = "no_results") {
            EmptyState(
                title = stringResource(R.string.members_no_results_title),
                message = stringResource(R.string.members_no_results_message),
                modifier = Modifier.animateItem().padding(top = 48.dp)
            )
        }
        else -> {
            if (content.active.isNotEmpty()) {
                item(key = "active") {
                    Panel(modifier = Modifier.animateItem().padding(top = 8.dp)) {
                        content.active.forEachIndexed { index, row ->
                            MemberRow(row, currency, onClick = { onAction(MembersRosterUiAction.ClickMember(row.userId)) }, showDivider = index > 0)
                        }
                    }
                }
            }
            if (content.noLongerActive.isNotEmpty()) {
                item(key = "inactive") {
                    Column(Modifier.animateItem()) {
                        PanelLabel(text = stringResource(R.string.members_no_longer_active))
                        Panel {
                            content.noLongerActive.forEachIndexed { index, row ->
                                MemberRow(row, currency, onClick = { onAction(MembersRosterUiAction.ClickMember(row.userId)) }, showDivider = index > 0)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One member: their face, name, what they have paid in, and "Admin" for the admin. */
@Composable
internal fun MemberRow(row: MemberRowContent, currency: Currency, onClick: () -> Unit, showDivider: Boolean) {
    val colors = MaterialTheme.colorScheme
    val line = when (val l = row.line) {
        is MemberLine.Totals -> stringResource(
            R.string.members_paid_in,
            MoneyText.plain(l.amount, currency),
            pluralStringResource(R.plurals.members_deposits, l.deposits.toInt(), l.deposits.toInt())
        )
        MemberLine.NoDeposits -> stringResource(R.string.members_no_deposits)
        MemberLine.Invited -> stringResource(R.string.members_invited)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .topDivider(showDivider, colors.outlineVariant, DesignTokens.RowDividerInsetWithAvatar)
            .defaultMinSize(minHeight = DesignTokens.MinTouchTarget)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = DesignTokens.RowPaddingHorizontal, vertical = DesignTokens.RowPaddingVertical),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Avatar(initials = row.initials, isSelf = row.isSelf)
        Column(Modifier.weight(1f)) {
            Text(row.name.asString(), style = FundCircleType.rowTitle, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(line, style = FundCircleType.rowDetail, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (row.isAdmin) {
            Text(stringResource(R.string.members_admin), style = FundCircleType.rowDetail, color = colors.onSurfaceVariant)
        }
    }
}
