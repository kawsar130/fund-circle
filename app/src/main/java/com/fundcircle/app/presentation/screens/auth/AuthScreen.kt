package com.fundcircle.app.presentation.screens.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fundcircle.app.R
import com.fundcircle.app.data.datasource.remote.GoogleAuthClient
import com.fundcircle.app.data.datasource.remote.GoogleSignInResult
import com.fundcircle.app.presentation.components.GoogleIcon
import com.fundcircle.app.presentation.components.PrimaryButton
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType
import kotlinx.coroutines.flow.collectLatest

@Composable
fun AuthScreen(
    onNavigateToHub: () -> Unit,
    onNavigateToDashboard: (String) -> Unit,
    modifier: Modifier = Modifier,
    accountDeleted: Boolean = false,
    viewModel: AuthViewModel = hiltViewModel(),
    googleAuthClient: GoogleAuthClient? = null
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val authClient = remember(googleAuthClient, context) {
        googleAuthClient ?: GoogleAuthClient(CredentialManager.create(context))
    }

    BackHandler(enabled = uiState.isLoading) {
        viewModel.onAction(AuthUiAction.GoogleSignInCancelled)
    }

    LaunchedEffect(viewModel.uiEffect) {
        viewModel.uiEffect.collectLatest { effect ->
            when (effect) {
                is AuthUiEffect.LaunchGoogleSignIn -> {
                    when (val result = authClient.getGoogleIdToken(context)) {
                        is GoogleSignInResult.Success -> {
                            viewModel.onAction(AuthUiAction.GoogleTokenReceived(result.idToken))
                        }
                        is GoogleSignInResult.Cancelled -> {
                            viewModel.onAction(AuthUiAction.GoogleSignInCancelled)
                        }
                        is GoogleSignInResult.Failure -> {
                            viewModel.onAction(
                                AuthUiAction.GoogleSignInFailed(result.error)
                            )
                        }
                    }
                }
                is AuthUiEffect.NavigateToHub -> {
                    onNavigateToHub()
                }
                is AuthUiEffect.NavigateToDashboard -> {
                    onNavigateToDashboard(effect.fundId)
                }
            }
        }
    }

    SignInContent(
        state = uiState,
        onSignIn = { viewModel.onAction(AuthUiAction.SignInClicked) },
        modifier = modifier,
        accountDeleted = accountDeleted
    )
}

/** Sign in (spec 6.1): the app name, one sentence, and the Google button. Nothing else. */
@Composable
fun SignInContent(
    state: AuthUiState,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    /** Shown once after the app restarts from deleting the account. */
    accountDeleted: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // Once signed in the app moves on by itself; stay quiet until it does.
        if (state.currentUser != null && !state.isLoading) return@Box
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = DesignTokens.ScreenEdge, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f))
            Text(
                text = stringResource(R.string.app_name),
                style = FundCircleType.screenTitle,
                color = colors.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(R.string.sign_in_sentence),
                style = FundCircleType.heroLabel,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp)
            )
            Spacer(Modifier.weight(1f))
            PrimaryButton(
                text = stringResource(if (state.isLoading) R.string.auth_loading_signing_in else R.string.sign_in_google),
                onClick = onSignIn,
                enabled = !state.isLoading,
                leading = if (state.isLoading) null else ({ GoogleIcon(size = 20.dp) })
            )
            // The slot always holds the space the longest message takes at this width and text size, so the
            // button doesn't jump when a message appears. The reserving copy is invisible and unread.
            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 12.dp), contentAlignment = Alignment.TopCenter) {
                Text(
                    text = stringResource(R.string.auth_error_no_accounts),
                    style = FundCircleType.rowDetail,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.alpha(0f).clearAndSetSemantics {}
                )
                val message = state.errorMessage?.asString() ?: if (accountDeleted) stringResource(R.string.delete_account_done) else null
                message?.let {
                    Text(
                        text = it,
                        style = FundCircleType.rowDetail,
                        color = if (state.errorMessage != null) colors.error else colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            }
        }
    }
}
