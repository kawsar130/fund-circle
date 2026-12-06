package com.fundcircle.app.presentation.screens.account

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.fundcircle.app.R
import com.fundcircle.app.data.datasource.remote.GoogleAuthClient
import com.fundcircle.app.data.datasource.remote.GoogleSignInResult
import com.fundcircle.app.domain.model.CircleInDeletion
import com.fundcircle.app.domain.model.DeletionCase
import com.fundcircle.app.domain.model.MemberNames
import com.fundcircle.app.presentation.components.ButtonTone
import com.fundcircle.app.presentation.components.ChoiceSheet
import com.fundcircle.app.presentation.components.ConfirmDialog
import com.fundcircle.app.presentation.components.EmptyState
import com.fundcircle.app.presentation.components.FieldRow
import com.fundcircle.app.presentation.components.LinkRow
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.PanelLabel
import com.fundcircle.app.presentation.components.PrimaryButton
import com.fundcircle.app.presentation.components.RoundIconButton
import com.fundcircle.app.presentation.components.ScreenTitle
import com.fundcircle.app.presentation.components.StatusLine
import com.fundcircle.app.presentation.components.TopBar
import com.fundcircle.app.presentation.components.topDivider
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType

@Composable
fun DeleteAccountRoute(
    onNavigateBack: () -> Unit,
    onAccountDeleted: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DeleteAccountViewModel = hiltViewModel(),
    googleAuthClient: GoogleAuthClient? = null
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val authClient = remember(googleAuthClient, context) {
        googleAuthClient ?: GoogleAuthClient(CredentialManager.create(context))
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    // Only while the screen is visible: Android refuses to start the app afresh from the background,
    // so a deletion that finishes while the person is elsewhere restarts it when they come back.
    LaunchedEffect(viewModel.uiEffect, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.uiEffect.collect { effect ->
                when (effect) {
                    DeleteAccountUiEffect.NavigateBack -> onNavigateBack()
                    DeleteAccountUiEffect.AccountDeleted -> onAccountDeleted()
                }
            }
        }
    }

    // Firebase deletes an account only after a fresh sign-in, so ask Google first. Keyed on the state:
    // a screen made afresh while still waiting (rotation) asks again rather than dropping the request.
    LaunchedEffect(state.awaitingSignIn) {
        if (!state.awaitingSignIn) return@LaunchedEffect
        when (val result = authClient.getGoogleIdToken(context)) {
            is GoogleSignInResult.Success -> viewModel.onAction(DeleteAccountUiAction.SignedIn(result.idToken))
            is GoogleSignInResult.Failure -> viewModel.onAction(DeleteAccountUiAction.SignInFailed(result.error))
            GoogleSignInResult.Cancelled -> viewModel.onAction(DeleteAccountUiAction.SignInCancelled)
        }
    }

    DeleteAccountScreen(state = state, onAction = viewModel::onAction, modifier = modifier)
}

/** Delete account: who takes over, what happens to each circle, then a Danger button. */
@Composable
fun DeleteAccountScreen(
    state: DeleteAccountUiState,
    onAction: (DeleteAccountUiAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    // Mid-deletion, Back would leave a half-finished run behind the screen; the status line says
    // it is deleting. Otherwise the system's (predictive) Back leaves the screen as usual.
    BackHandler(enabled = state.isDeleting) {}
    Column(modifier = modifier.fillMaxSize().background(colors.background)) {
        TopBar(
            modifier = Modifier.background(colors.background),
            navigation = {
                RoundIconButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = stringResource(R.string.common_back),
                    onClick = { onAction(DeleteAccountUiAction.Back) },
                    enabled = !state.isDeleting
                )
            }
        )
        val loadError = state.loadError
        when {
            loadError != null -> EmptyState(
                title = loadError.asString(),
                message = stringResource(R.string.members_error_message),
                actionLabel = stringResource(R.string.home_retry),
                onAction = { onAction(DeleteAccountUiAction.RetryLoad) },
                modifier = Modifier.padding(top = 48.dp)
            )
            state.isLoading -> Unit // Quiet while loading (spec 10).
            else -> DeleteAccountContent(state, onAction, Modifier.weight(1f))
        }
    }

    state.pickingFor?.let { fundId ->
        val circle = state.circles.firstOrNull { it.circle.id == fundId }
        ChoiceSheet(
            title = stringResource(R.string.delete_account_new_admins),
            choices = circle?.candidates.orEmpty(),
            label = { MemberNames.display(it.name).ifBlank { it.email } },
            detail = { it.email },
            selected = state.chosenAdmins[fundId],
            onChoose = { onAction(DeleteAccountUiAction.AdminChosen(it)) },
            onDismiss = { onAction(DeleteAccountUiAction.DismissPicker) }
        )
    }
    if (state.showConfirm) {
        ConfirmDialog(
            title = stringResource(R.string.delete_account_confirm_title),
            message = stringResource(R.string.delete_account_confirm_body),
            confirmText = stringResource(R.string.delete_account_confirm_action),
            onConfirm = { onAction(DeleteAccountUiAction.ConfirmClicked) },
            onDismiss = { onAction(DeleteAccountUiAction.DismissConfirm) },
            isDanger = true
        )
    }
}

@Composable
private fun DeleteAccountContent(state: DeleteAccountUiState, onAction: (DeleteAccountUiAction) -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 32.dp)
    ) {
        ScreenTitle(text = stringResource(R.string.delete_account_title))
        Text(
            text = stringResource(R.string.delete_account_body),
            style = FundCircleType.rowDetail,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = DesignTokens.ScreenEdge, vertical = 4.dp)
        )
        if (state.isOffline) {
            StatusLine(
                icon = Icons.Outlined.CloudOff,
                text = stringResource(R.string.home_offline),
                modifier = Modifier.padding(horizontal = DesignTokens.ScreenEdge, vertical = 4.dp)
            )
        }

        if (state.needsNewAdmin.isNotEmpty()) {
            PanelLabel(text = stringResource(R.string.delete_account_new_admins), modifier = Modifier.padding(top = 16.dp))
            Panel {
                state.needsNewAdmin.forEachIndexed { index, item ->
                    val chosen = state.chosenAdmins[item.circle.id]
                    // Two lines, so a long circle name never squeezes out who takes over.
                    LinkRow(
                        text = item.circle.name,
                        detail = chosen?.let { MemberNames.display(it.name).ifBlank { it.email } }
                            ?: stringResource(R.string.delete_account_choose),
                        onClick = { onAction(DeleteAccountUiAction.PickAdmin(item.circle.id)) },
                        showDivider = index > 0
                    )
                }
            }
        }

        if (state.circles.isNotEmpty()) {
            PanelLabel(text = stringResource(R.string.delete_account_circles), modifier = Modifier.padding(top = 16.dp))
            Panel {
                state.circles.forEachIndexed { index, item ->
                    CircleCaseRow(item, state, showDivider = index > 0)
                }
            }
        }

        Text(
            text = stringResource(R.string.delete_account_note),
            style = FundCircleType.rowDetail,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(start = DesignTokens.ScreenEdge, end = DesignTokens.ScreenEdge, top = 12.dp)
        )
        // Why the last attempt stopped, or that it's running; read out when it changes.
        val status = when {
            state.isDeleting -> stringResource(R.string.delete_account_deleting)
            else -> state.error?.asString()
        }
        Text(
            text = status.orEmpty(),
            style = FundCircleType.rowDetail,
            color = if (state.isDeleting) colors.onSurfaceVariant else colors.error,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 1.dp)
                .padding(start = DesignTokens.ScreenEdge, end = DesignTokens.ScreenEdge, top = 12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
        PrimaryButton(
            text = stringResource(R.string.delete_account_button),
            onClick = { onAction(DeleteAccountUiAction.DeleteClicked) },
            enabled = state.canDelete,
            tone = ButtonTone.Danger,
            modifier = Modifier.padding(start = DesignTokens.ScreenEdge, end = DesignTokens.ScreenEdge, top = 16.dp)
        )
    }
}

@Composable
private fun CircleCaseRow(item: CircleInDeletion, state: DeleteAccountUiState, showDivider: Boolean) {
    val chosen = state.chosenAdmins[item.circle.id]
    val line = when (item.case) {
        DeletionCase.ONLY_YOURS -> stringResource(R.string.delete_account_case_only_yours)
        DeletionCase.HAND_OVER -> chosen
            ?.let { stringResource(R.string.delete_account_case_hand_over, MemberNames.display(it.name).ifBlank { it.email }) }
            ?: stringResource(R.string.delete_account_case_hand_over_unchosen)
        DeletionCase.LAST_ONE -> stringResource(R.string.delete_account_case_last_one)
        DeletionCase.LEAVE -> stringResource(R.string.delete_account_case_leave)
    }
    // The circle's name above what happens to it, so a long name never squeezes the line out.
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = DesignTokens.MinTouchTarget)
            .topDivider(showDivider, colors.outlineVariant, DesignTokens.RowPaddingHorizontal)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = DesignTokens.RowPaddingHorizontal, vertical = 13.dp)
    ) {
        Text(text = item.circle.name, style = FundCircleType.rowTitle, color = colors.onSurface)
        Text(text = line, style = FundCircleType.rowDetail, color = colors.onSurfaceVariant)
    }
}
