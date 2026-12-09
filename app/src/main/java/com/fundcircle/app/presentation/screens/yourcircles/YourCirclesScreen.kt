package com.fundcircle.app.presentation.screens.yourcircles

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fundcircle.app.R
import com.fundcircle.app.presentation.common.CollectEffects
import com.fundcircle.app.presentation.common.extractInitials
import com.fundcircle.app.presentation.components.Avatar
import com.fundcircle.app.presentation.components.ConfirmDialog
import com.fundcircle.app.presentation.components.EmptyState
import com.fundcircle.app.presentation.components.LinkRow
import com.fundcircle.app.presentation.components.LoadingPlaceholder
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.ScreenWithSnackbar
import com.fundcircle.app.presentation.components.SheetBarsFollowTheme
import com.fundcircle.app.presentation.components.StatusLine
import com.fundcircle.app.presentation.components.TopBar
import com.fundcircle.app.presentation.components.rememberScreenMessages
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType

@Composable
fun YourCirclesRoute(
    onNavigateToHome: (String) -> Unit,
    onNavigateToCreateCircle: () -> Unit,
    modifier: Modifier = Modifier,
    onSignedOut: () -> Unit = {},
    onNavigateToDeleteAccount: () -> Unit = {},
    viewModel: YourCirclesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messages = rememberScreenMessages()

    CollectEffects(viewModel.uiEffect) { effect ->
        when (effect) {
            is YourCirclesUiEffect.NavigateToHome -> onNavigateToHome(effect.fundId)
            is YourCirclesUiEffect.NavigateToCreateCircle -> onNavigateToCreateCircle()
            is YourCirclesUiEffect.SignedOut -> onSignedOut()
            YourCirclesUiEffect.NavigateToDeleteAccount -> onNavigateToDeleteAccount()
            is YourCirclesUiEffect.ShowSnackbar -> messages.show(effect.message)
        }
    }
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { error ->
            messages.showAndWait(error)
            viewModel.onAction(YourCirclesUiAction.DismissError)
        }
    }

    ScreenWithSnackbar(messages = messages, modifier = modifier) {
        YourCirclesScreen(state = state, onAction = viewModel::onAction)
    }
}

/** Your circles (spec 6.2): every circle in one list, and the account behind the avatar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun YourCirclesScreen(
    state: YourCirclesUiState,
    onAction: (YourCirclesUiAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val accountName = stringResource(R.string.your_circles_account_cd)
    // The top bar stays put; the list scrolls under it, never under the status bar.
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopBar(
            modifier = Modifier.background(MaterialTheme.colorScheme.background),
            title = stringResource(R.string.your_circles_title),
            actions = {
                state.accountEmail?.let { email ->
                    Box(
                        modifier = Modifier
                            .size(DesignTokens.MinTouchTarget)
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { onAction(YourCirclesUiAction.OpenAccount) }
                            .semantics { contentDescription = accountName },
                        contentAlignment = Alignment.Center
                    ) {
                        Avatar(initials = extractInitials(email.substringBefore('@')), isSelf = true)
                    }
                }
            }
        )
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 32.dp)
        ) {
            if (state.isOffline) {
                item(key = "offline") {
                    Box(Modifier.animateItem().fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                        StatusLine(icon = Icons.Outlined.CloudOff, text = stringResource(R.string.common_offline))
                    }
                }
            }
            when {
                state.isLoading -> item(key = "loading") { LoadingPlaceholder(Modifier.animateItem()) } // Quiet loading (spec 10).
                state.isEmpty -> item(key = "empty") {
                    EmptyState(
                        modifier = Modifier.animateItem(),
                        title = stringResource(R.string.your_circles_empty_title),
                        message = stringResource(R.string.your_circles_empty_message),
                        actionLabel = stringResource(R.string.your_circles_new_circle),
                        onAction = { onAction(YourCirclesUiAction.CreateCircleClicked) }
                    )
                }
                else -> {
                    item(key = "list") {
                        Panel(modifier = Modifier.animateItem().padding(top = 12.dp)) {
                            state.circles.forEachIndexed { index, circle ->
                                CircleRow(circle, showDivider = index > 0) { onAction(YourCirclesUiAction.CircleSelected(circle.id)) }
                            }
                            if (state.canCreateMoreCircles) {
                                LinkRow(
                                    text = stringResource(R.string.your_circles_new_circle),
                                    onClick = { onAction(YourCirclesUiAction.CreateCircleClicked) },
                                    showDivider = state.circles.isNotEmpty()
                                )
                            }
                        }
                    }
                    if (!state.canCreateMoreCircles) {
                        item(key = "limit") {
                            Text(
                                text = stringResource(R.string.your_circles_limit_line),
                                style = FundCircleType.rowDetail,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.animateItem().padding(horizontal = DesignTokens.PanelLabelStart, vertical = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (state.showAccountSheet && state.accountEmail != null) {
        ModalBottomSheet(
            onDismissRequest = { onAction(YourCirclesUiAction.DismissAccount) },
            shape = DesignTokens.SheetShape,
            containerColor = MaterialTheme.colorScheme.background
        ) {
            SheetBarsFollowTheme()
            Column(Modifier.padding(bottom = 24.dp)) {
                Text(
                    text = state.accountEmail,
                    style = FundCircleType.rowTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = DesignTokens.ScreenEdge, vertical = 12.dp)
                )
                val uriHandler = LocalUriHandler.current
                val privacyUrl = stringResource(R.string.your_circles_privacy_policy_url)
                Panel {
                    LinkRow(
                        text = stringResource(R.string.your_circles_privacy_policy),
                        onClickLabel = stringResource(R.string.your_circles_privacy_policy_open),
                        // AndroidUriHandler throws IllegalArgumentException when no app can open a link.
                        onClick = {
                            try {
                                uriHandler.openUri(privacyUrl)
                            } catch (_: IllegalArgumentException) {
                            }
                        }
                    )
                }
                Panel(modifier = Modifier.padding(top = 12.dp)) {
                    LinkRow(
                        text = stringResource(R.string.your_circles_sign_out),
                        onClick = { onAction(YourCirclesUiAction.SignOutClicked) },
                        isDanger = true
                    )
                    LinkRow(
                        text = stringResource(R.string.your_circles_delete_account),
                        onClick = { onAction(YourCirclesUiAction.DeleteAccountClicked) },
                        isDanger = true,
                        showDivider = true
                    )
                }
            }
        }
    }

    if (state.showSignOutConfirm) {
        SignOutConfirmDialog(
            isSigningOut = state.isSigningOut,
            onConfirm = { onAction(YourCirclesUiAction.ConfirmSignOut) },
            onDismiss = { onAction(YourCirclesUiAction.DismissSignOut) }
        )
    }

    if (state.showUnsyncedWarning) {
        // Signing out erases this phone's copy, and with it any change still waiting to sync.
        ConfirmDialog(
            title = stringResource(R.string.your_circles_unsynced_title),
            message = stringResource(R.string.your_circles_unsynced_body),
            confirmText = stringResource(R.string.your_circles_sign_out_anyway),
            onConfirm = { onAction(YourCirclesUiAction.SignOutAnyway) },
            onDismiss = { onAction(YourCirclesUiAction.DismissSignOut) },
            isDanger = true,
            isBusy = state.isSigningOut
        )
    }
}

/** One circle: name, "5 members, you manage it", and the balance on the right. */
@Composable
private fun CircleRow(circle: CircleListItem, showDivider: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val members = pluralStringResource(R.plurals.your_circles_circle_members, circle.memberCount, circle.memberCount)
    val managed = if (circle.isManagedByMe) stringResource(R.string.your_circles_circle_managed, members) else members
    val detail = if (circle.isLocked) stringResource(R.string.your_circles_circle_locked, managed) else managed
    Column {
        if (showDivider) {
            Box(
                Modifier
                    .padding(start = DesignTokens.RowPaddingHorizontal)
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.outlineVariant)
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = DesignTokens.MinTouchTarget)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) {}
                .padding(horizontal = DesignTokens.RowPaddingHorizontal, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(circle.name, style = FundCircleType.rowTitle, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(detail, style = FundCircleType.rowDetail, color = colors.onSurfaceVariant)
            }
            Text(circle.balance, style = FundCircleType.rowAmount, color = colors.onSurface, maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun SignOutConfirmDialog(isSigningOut: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    ConfirmDialog(
        title = stringResource(R.string.your_circles_sign_out_dialog_title),
        message = stringResource(R.string.your_circles_sign_out_dialog_body),
        confirmText = stringResource(R.string.your_circles_sign_out),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        isDanger = true,
        isBusy = isSigningOut
    )
}
