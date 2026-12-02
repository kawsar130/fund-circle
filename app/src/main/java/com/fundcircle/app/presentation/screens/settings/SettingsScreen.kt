package com.fundcircle.app.presentation.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fundcircle.app.R
import com.fundcircle.app.core.theme.AppearanceMode
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.MemberNames
import com.fundcircle.app.presentation.components.ChoiceSheet
import com.fundcircle.app.presentation.components.ConfirmDialog
import com.fundcircle.app.presentation.components.EmptyState
import com.fundcircle.app.presentation.components.FieldRow
import com.fundcircle.app.presentation.components.LinkRow
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.RoundIconButton
import com.fundcircle.app.presentation.components.ScreenTitle
import com.fundcircle.app.presentation.components.StatusLine
import com.fundcircle.app.presentation.components.TopBar
import com.fundcircle.app.presentation.screens.create.labelRes
import com.fundcircle.app.presentation.theme.DesignTokens
import kotlinx.coroutines.launch

@Composable
fun SettingsRoute(
    fundId: String,
    onNavigateToHub: () -> Unit,
    onNavigateToProfile: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(viewModel.uiEffect) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                SettingsUiEffect.NavigateBack -> onNavigateBack()
                SettingsUiEffect.NavigateToHub -> onNavigateToHub()
                is SettingsUiEffect.NavigateToProfile -> onNavigateToProfile(effect.fundId)
                // Never wait on a message here: navigation queued behind it would run late, after Back.
                is SettingsUiEffect.ShowSnackbar -> scope.launch { snackbarHostState.showSnackbar(effect.message.asString(context)) }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        CircleSettingsScreen(state = state, onAction = viewModel::onAction)
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
        )
    }
}

private fun AppearanceMode.labelRes(): Int = when (this) {
    AppearanceMode.SYSTEM -> R.string.settings_appearance_system
    AppearanceMode.LIGHT -> R.string.settings_appearance_light
    AppearanceMode.DARK -> R.string.settings_appearance_dark
}

/** Circle settings (spec 6.12): you, the circle, the admin's two tools, and leaving. */
@Composable
fun CircleSettingsScreen(
    state: SettingsUiState,
    onAction: (SettingsUiAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        TopBar(
            modifier = Modifier.background(colors.background),
            navigation = {
                RoundIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.common_back),
                    onClick = { onAction(SettingsUiAction.NavigateBack) }
                )
            }
        )
        val error = state.loadError
        when {
            error != null -> EmptyState(
                title = error.asString(),
                message = stringResource(R.string.members_error_message),
                actionLabel = stringResource(R.string.home_retry),
                onAction = { onAction(SettingsUiAction.Retry) },
                modifier = Modifier.padding(top = 48.dp)
            )
            state.isLoading -> Unit // Quiet while loading (spec 10).
            else -> Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 32.dp)
            ) {
                ScreenTitle(text = stringResource(R.string.settings_screen_title))
                if (state.isOffline) {
                    StatusLine(
                        icon = Icons.Outlined.CloudOff,
                        text = stringResource(R.string.home_offline),
                        modifier = Modifier.padding(horizontal = DesignTokens.ScreenEdge, vertical = 4.dp)
                    )
                }
                Panel(modifier = Modifier.padding(top = 8.dp)) {
                    LinkRow(text = stringResource(R.string.settings_my_details), onClick = { onAction(SettingsUiAction.ClickMyProfile) })
                    FieldRow(
                        label = stringResource(R.string.settings_appearance),
                        value = stringResource(state.appearance.labelRes()),
                        onClick = { onAction(SettingsUiAction.OpenAppearanceSheet) },
                        showDivider = true
                    )
                    // The currency is fixed when the circle is made, so the row opens nothing.
                    FieldRow(
                        label = stringResource(R.string.settings_currency),
                        value = stringResource((state.circle?.currency ?: Currency.BDT).labelRes()),
                        showDivider = true
                    )
                }
                if (state.isAdmin) {
                    Panel(modifier = Modifier.padding(top = 24.dp)) {
                        LinkRow(text = stringResource(R.string.settings_transfer), onClick = { onAction(SettingsUiAction.OpenTransferSheet) })
                        // While the dialog is open the row matches it, even once the circle's own
                        // snapshot flips mid-save; otherwise it follows the circle.
                        val unlocks = state.lockDialog?.let { it == LockDialog.UNLOCK } ?: state.isCircleLocked
                        LinkRow(
                            text = stringResource(if (unlocks) R.string.settings_unlock else R.string.settings_lock),
                            onClick = { onAction(SettingsUiAction.OpenLockDialog) },
                            showDivider = true
                        )
                    }
                }
                Panel(modifier = Modifier.padding(top = 24.dp)) {
                    LinkRow(text = stringResource(R.string.settings_leave), onClick = { onAction(SettingsUiAction.OpenLeaveDialog) }, isDanger = true)
                }
            }
        }
    }

    SettingsSheetsAndDialogs(state, onAction)
}

@Composable
private fun SettingsSheetsAndDialogs(state: SettingsUiState, onAction: (SettingsUiAction) -> Unit) {
    if (state.showAppearanceSheet) {
        ChoiceSheet(
            title = stringResource(R.string.settings_appearance),
            choices = AppearanceMode.entries,
            label = { stringResource(it.labelRes()) },
            selected = state.appearance,
            onChoose = { onAction(SettingsUiAction.SetAppearance(it)) },
            onDismiss = { onAction(SettingsUiAction.DismissAppearanceSheet) }
        )
    }
    if (state.showTransferSheet) {
        ChoiceSheet(
            title = stringResource(R.string.settings_transfer),
            choices = state.activeMembers,
            label = { MemberNames.display(it.name).ifBlank { it.email } },
            detail = { it.email },
            selected = null,
            onChoose = { onAction(SettingsUiAction.ChooseNewAdmin(it)) },
            onDismiss = { onAction(SettingsUiAction.DismissTransfer) },
            emptyText = stringResource(R.string.settings_transfer_none),
            asActions = true
        )
    }
    state.transferTo?.let { member ->
        ConfirmDialog(
            title = stringResource(R.string.settings_confirm_transfer_title, MemberNames.display(member.name).ifBlank { member.email }),
            message = stringResource(R.string.settings_confirm_transfer_body),
            confirmText = stringResource(R.string.settings_confirm_transfer_button),
            onConfirm = { onAction(SettingsUiAction.ConfirmTransferAdmin) },
            onDismiss = { onAction(SettingsUiAction.DismissDialogs) },
            isBusy = state.isActionInProgress
        )
    }
    if (state.lockDialog != null) {
        // Fixed when the dialog opens, so its title doesn't flip while the lock saves.
        val unlocking = state.lockDialog == LockDialog.UNLOCK
        ConfirmDialog(
            title = stringResource(if (unlocking) R.string.settings_confirm_unlock_title else R.string.settings_confirm_lock_title),
            message = stringResource(if (unlocking) R.string.settings_confirm_unlock_body else R.string.settings_confirm_lock_body),
            confirmText = stringResource(if (unlocking) R.string.settings_unlock else R.string.settings_lock),
            onConfirm = { onAction(SettingsUiAction.ConfirmToggleCircleLock) },
            onDismiss = { onAction(SettingsUiAction.DismissDialogs) },
            isBusy = state.isActionInProgress
        )
    }
    if (state.showLeaveDialog) {
        ConfirmDialog(
            title = stringResource(R.string.settings_confirm_leave_title),
            message = stringResource(R.string.settings_confirm_leave_body),
            confirmText = stringResource(R.string.settings_leave),
            onConfirm = { onAction(SettingsUiAction.ConfirmLeaveCircle) },
            onDismiss = { onAction(SettingsUiAction.DismissDialogs) },
            isDanger = true,
            isBusy = state.isActionInProgress
        )
    }
}
