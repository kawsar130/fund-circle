package com.fundcircle.app.presentation.screens.members.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fundcircle.app.R
import com.fundcircle.app.core.common.AmountFormatter
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.presentation.common.asText
import com.fundcircle.app.presentation.components.Avatar
import com.fundcircle.app.presentation.components.Chevron
import com.fundcircle.app.presentation.components.ConfirmDialog
import com.fundcircle.app.presentation.components.EmptyState
import com.fundcircle.app.presentation.components.EntryRow
import com.fundcircle.app.presentation.components.FieldRow
import com.fundcircle.app.presentation.components.HeroAmount
import com.fundcircle.app.presentation.components.LinkRow
import com.fundcircle.app.presentation.components.LoadingPlaceholder
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.PanelLabel
import com.fundcircle.app.presentation.components.RoundIconButton
import com.fundcircle.app.presentation.components.StatusLine
import com.fundcircle.app.presentation.components.TopBar
import com.fundcircle.app.presentation.components.TopBarTextAction
import com.fundcircle.app.presentation.components.topDivider
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType
import kotlinx.coroutines.launch

@Composable
fun MemberDetailRoute(
    fundId: String,
    userId: String,
    onNavigateBack: () -> Unit,
    onNavigateToTransactionDetail: (String, String, Boolean) -> Unit,
    onNavigateToProfileEdit: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MemberDetailViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(fundId, userId) { viewModel.onAction(MemberDetailUiAction.Init(fundId, userId)) }
    LaunchedEffect(viewModel.uiEffect) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is MemberDetailUiEffect.NavigateToTransactionDetail -> onNavigateToTransactionDetail(effect.fundId, effect.txId, effect.isExpense)
                is MemberDetailUiEffect.NavigateToProfileEdit -> onNavigateToProfileEdit(effect.fundId)
                MemberDetailUiEffect.NavigateBack -> onNavigateBack()
                // Never wait on a message here: navigation queued behind it would run late, after Back.
                is MemberDetailUiEffect.ShowSnackbar -> scope.launch { snackbarHostState.showSnackbar(effect.message.asString(context)) }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        MemberDetailScreen(state = state, onAction = viewModel::onAction)
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
        )
    }
}

/** Member (spec 6.9): who they are, what they have paid in, their deposits, and the admin's tools. */
/** The test tag of the row that says the details failed, or that they are loading again. */
internal const val DETAILS_RETRY_TAG = "detailsRetry"

@Composable
fun MemberDetailScreen(
    state: MemberDetailUiState,
    onAction: (MemberDetailUiAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val page = state.page
    val error = state.loadError
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopBar(
            modifier = Modifier.background(MaterialTheme.colorScheme.background),
            navigation = {
                RoundIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.common_back),
                    onClick = { onAction(MemberDetailUiAction.NavigateBack) }
                )
            }
        )
        when {
            state.memberMissing -> EmptyState(
                title = stringResource(R.string.member_error_not_found),
                message = null,
                modifier = Modifier.padding(top = 48.dp)
            )
            error != null -> EmptyState(
                title = error.asString(),
                message = stringResource(R.string.members_error_message),
                actionLabel = stringResource(R.string.home_retry),
                onAction = { onAction(MemberDetailUiAction.Refresh) },
                modifier = Modifier.padding(top = 48.dp)
            )
            page != null -> MemberContent(state, page, onAction, Modifier.weight(1f))
            else -> LoadingPlaceholder() // Quiet loading (spec 10).
        }
    }

    val pending = state.pendingAction
    if (pending != null && page != null) {
        val (title, body, button) = when (pending) {
            MemberAction.DEACTIVATE -> Triple(R.string.member_dialog_deactivate_title, R.string.member_dialog_deactivate_body, R.string.member_dialog_deactivate_button)
            MemberAction.MARK_LEFT -> Triple(R.string.member_dialog_left_title, R.string.member_dialog_left_body, R.string.member_dialog_left_button)
            MemberAction.REACTIVATE -> Triple(R.string.member_dialog_reactivate_title, R.string.member_dialog_reactivate_body, R.string.member_dialog_reactivate_button)
        }
        ConfirmDialog(
            title = stringResource(title),
            message = stringResource(body),
            confirmText = stringResource(button),
            onConfirm = { onAction(MemberDetailUiAction.ConfirmStatusChange) },
            onDismiss = { onAction(MemberDetailUiAction.DismissStatusChangeDialog) },
            isDanger = pending != MemberAction.REACTIVATE,
            isBusy = state.isUpdatingStatus
        )
    }
}

@Composable
private fun MemberContent(
    state: MemberDetailUiState,
    page: MemberPageContent,
    onAction: (MemberDetailUiAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val currency = state.circle?.currency ?: Currency.BDT
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 32.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = DesignTokens.ScreenEdge, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Avatar(initials = page.initials, isSelf = page.isSelf, size = 64.dp)
            Text(page.name, style = FundCircleType.screenTitle, color = colors.onSurface, textAlign = TextAlign.Center)
            Text(page.subtitle.asString(), style = FundCircleType.rowDetail, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        HeroAmount(
            label = stringResource(R.string.member_paid_in),
            currencySymbol = currency.symbol,
            amount = AmountFormatter.format(page.paidIn),
            summary = if (page.depositCount > 0) {
                pluralStringResource(R.plurals.members_deposits, page.depositCount.toInt(), page.depositCount.toInt())
            } else {
                stringResource(R.string.members_no_deposits)
            },
            modifier = Modifier.padding(top = 16.dp)
        )
        if (state.isOffline) {
            StatusLine(
                icon = Icons.Outlined.CloudOff,
                text = stringResource(R.string.home_offline),
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp)
            )
        }

        // With no deposits the hero already says so; an empty panel would say it twice.
        if (page.deposits.isNotEmpty()) {
            PanelLabel(text = stringResource(R.string.member_deposits), modifier = Modifier.padding(top = 12.dp))
        }
        if (page.deposits.isNotEmpty()) Panel {
            page.deposits.forEachIndexed { index, deposit ->
                val row = deposit.row
                EntryRow(
                    title = row.title.asString(),
                    detail = row.detail.asText(),
                    amount = row.amount,
                    direction = row.direction,
                    leading = row.leading,
                    isReversed = row.isReversed,
                    isPendingSync = row.isPendingSync,
                    showDivider = index > 0,
                    onClick = { onAction(MemberDetailUiAction.ClickDeposit(deposit.id)) }
                )
            }
        }

        if (page.isSelf) {
            Panel(modifier = Modifier.padding(top = 24.dp)) {
                LinkRow(text = stringResource(R.string.member_my_details), onClick = { onAction(MemberDetailUiAction.NavigateToProfileEdit) })
            }
        }

        page.details?.let { details ->
            PanelLabel(text = stringResource(R.string.member_details), modifier = Modifier.padding(top = 12.dp))
            Panel {
                val notProvided = stringResource(R.string.member_not_provided)
                // A failed load is not the same as nothing given: say so and offer Try again.
                if (page.detailsFailed) {
                    DetailsRetryRow(loading = state.kycLoading, onRetry = { onAction(MemberDetailUiAction.RetryDetails) })
                }
                // The member number and phone come from the member record, so they still show.
                val shown = if (page.detailsFailed) {
                    details.filter { it.label == R.string.member_fact_number || it.label == R.string.member_fact_phone }
                } else {
                    details
                }
                shown.forEachIndexed { index, fact ->
                    val divider = page.detailsFailed || index > 0
                    if (fact.label == R.string.member_fact_nid && fact.value != null) {
                        NidRow(value = fact.value.asString(), revealed = state.isNidRevealed, onToggle = { onAction(MemberDetailUiAction.ToggleRevealNid) }, showDivider = divider)
                    } else {
                        FieldRow(
                            label = stringResource(fact.label),
                            value = fact.value?.asString(),
                            placeholder = notProvided,
                            showDivider = divider
                        )
                    }
                }
            }
        }

        if (page.actions.isNotEmpty()) {
            Panel(modifier = Modifier.padding(top = 24.dp)) {
                page.actions.forEachIndexed { index, action ->
                    LinkRow(
                        text = stringResource(
                            when (action) {
                                MemberAction.DEACTIVATE -> R.string.member_action_deactivate
                                MemberAction.MARK_LEFT -> R.string.member_action_mark_left
                                MemberAction.REACTIVATE -> R.string.member_action_reactivate
                            }
                        ),
                        onClick = { onAction(MemberDetailUiAction.RequestStatusChange(action)) },
                        isDanger = action != MemberAction.REACTIVATE,
                        showDivider = index > 0
                    )
                }
            }
        }
    }
}

/** National ID, masked until "Show" is tapped, as today. */
@Composable
private fun NidRow(value: String, revealed: Boolean, onToggle: () -> Unit, showDivider: Boolean) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .topDivider(showDivider, colors.outlineVariant, DesignTokens.RowPaddingHorizontal)
            .defaultMinSize(minHeight = DesignTokens.MinTouchTarget)
            .padding(start = DesignTokens.RowPaddingHorizontal, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // The label and the number are read together; Show stays its own button.
        Row(
            modifier = Modifier.weight(1f).semantics(mergeDescendants = true) {},
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.member_fact_nid), style = FundCircleType.fieldText, color = colors.onSurface)
            Text(value, style = FundCircleType.fieldText, color = colors.onSurfaceVariant, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
        }
        TopBarTextAction(text = stringResource(if (revealed) R.string.member_hide else R.string.member_show), onClick = onToggle)
    }
}

/**
 * "Could not load these details. Try again." as a button, or "Loading these details…" with no click
 * while it loads. One node throughout, a polite live region, so TalkBack's focus stays on it and each
 * change is read out.
 */
@Composable
private fun DetailsRetryRow(loading: Boolean, onRetry: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = DesignTokens.MinTouchTarget)
            .testTag(DETAILS_RETRY_TAG)
            .then(if (loading) Modifier else Modifier.clickable(role = Role.Button, onClick = onRetry))
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = DesignTokens.RowPaddingHorizontal, vertical = 13.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(if (loading) R.string.member_details_loading else R.string.member_details_failed),
            style = FundCircleType.rowTitle,
            color = if (loading) colors.onSurfaceVariant else colors.onSurface,
            modifier = Modifier.weight(1f)
        )
        if (!loading) Chevron()
    }
}

