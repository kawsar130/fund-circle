package com.fundcircle.app.presentation.screens.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fundcircle.app.R
import com.fundcircle.app.core.security.PrivacyMaskUtils
import com.fundcircle.app.presentation.components.ChoiceSheet
import com.fundcircle.app.presentation.components.EmptyState
import com.fundcircle.app.presentation.components.FieldInputRow
import com.fundcircle.app.presentation.components.FieldRow
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.PanelLabel
import com.fundcircle.app.presentation.components.RoundIconButton
import com.fundcircle.app.presentation.components.ScreenTitle
import com.fundcircle.app.presentation.components.SheetBar
import com.fundcircle.app.presentation.components.SheetBarsFollowTheme
import com.fundcircle.app.presentation.components.TopBar
import com.fundcircle.app.presentation.components.TopBarTextAction
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType
import kotlinx.coroutines.launch

@Composable
fun ProfileEditRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    fundId: String = "",
    viewModel: ProfileEditViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(fundId) {
        if (fundId.isNotBlank() && fundId != state.fundId) viewModel.onAction(ProfileEditUiAction.Init(fundId))
    }
    LaunchedEffect(viewModel.uiEffect) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                ProfileEditUiEffect.NavigateBack -> onNavigateBack()
                is ProfileEditUiEffect.ShowSnackbar -> scope.launch { snackbarHostState.showSnackbar(effect.message.asString(context)) }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        MyDetailsScreen(state = state, onAction = viewModel::onAction)
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
        )
    }
}

/** My details (spec 6.11): about you and your nominee. Only the ID and nominee can change here. */
@Composable
fun MyDetailsScreen(
    state: ProfileEditUiState,
    onAction: (ProfileEditUiAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val notProvided = stringResource(R.string.member_not_provided)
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
                    onClick = { onAction(ProfileEditUiAction.NavigateBack) }
                )
            },
            actions = {
                if (state.loadError == null && !state.isLoading) {
                    TopBarTextAction(
                        text = stringResource(if (state.isSaving) R.string.my_details_saving else R.string.my_details_save),
                        onClick = { onAction(ProfileEditUiAction.Save) },
                        enabled = state.canSave
                    )
                }
            }
        )
        val error = state.loadError
        when {
            error != null -> EmptyState(
                title = error.asString(),
                message = stringResource(R.string.members_error_message),
                actionLabel = stringResource(R.string.home_retry),
                onAction = { onAction(ProfileEditUiAction.Retry) },
                modifier = Modifier.padding(top = 48.dp)
            )
            state.isLoading -> Unit // Quiet while loading (spec 10).
            else -> Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 32.dp)
            ) {
                ScreenTitle(text = stringResource(R.string.my_details_title))
                PanelLabel(text = stringResource(R.string.my_details_about_you))
                Panel {
                    FieldRow(label = stringResource(R.string.my_details_name), value = state.name.ifBlank { null }, placeholder = notProvided)
                    FieldRow(label = stringResource(R.string.my_details_phone), value = state.phone.ifBlank { null }, placeholder = notProvided, showDivider = true)
                    // Only the mask is ever shown; typing a new number replaces the stored one.
                    FieldRow(
                        label = stringResource(R.string.my_details_nid),
                        value = state.nidNumber.takeIf { it.isNotBlank() }?.let(PrivacyMaskUtils::maskNid),
                        placeholder = notProvided,
                        error = state.nidError?.asString(),
                        onClick = { onAction(ProfileEditUiAction.OpenNidSheet) },
                        showDivider = true
                    )
                }
                Note(stringResource(R.string.my_details_privacy), colors.onSurfaceVariant)

                PanelLabel(text = stringResource(R.string.my_details_nominee))
                Panel {
                    FieldInputRow(
                        label = stringResource(R.string.my_details_name),
                        value = state.nomineeName,
                        onValueChange = { onAction(ProfileEditUiAction.NomineeNameChanged(it)) },
                        error = state.nomineeNameError?.asString(),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                        singleLine = true
                    )
                    FieldRow(
                        label = stringResource(R.string.my_details_relationship),
                        value = state.nomineeRelation.ifBlank { null },
                        placeholder = notProvided,
                        error = state.nomineeRelationError?.asString(),
                        // Take focus off the nominee name first, or the keyboard comes back on it when
                        // the Relationship list closes.
                        onClick = {
                            focusManager.clearFocus()
                            onAction(ProfileEditUiAction.OpenRelationSheet)
                        },
                        showDivider = true
                    )
                    FieldInputRow(
                        label = stringResource(R.string.my_details_phone),
                        value = state.nomineePhone,
                        onValueChange = { onAction(ProfileEditUiAction.NomineePhoneChanged(it)) },
                        placeholder = stringResource(R.string.add_member_phone_placeholder),
                        error = state.nomineePhoneError?.asString(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                        singleLine = true,
                        showDivider = true
                    )
                }
                state.generalError?.let {
                    Note(it.asString(), colors.error, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
        }
    }

    if (state.showNidSheet) {
        NidSheet(state = state, onAction = onAction)
    }
    if (state.showRelationSheet) {
        val labels = RelationshipChoices.map { stringResource(it) }
        ChoiceSheet(
            title = stringResource(R.string.my_details_relationship),
            choices = labels,
            label = { it },
            selected = labels.firstOrNull { it.equals(state.nomineeRelation, ignoreCase = true) },
            onChoose = { onAction(ProfileEditUiAction.SelectRelation(it)) },
            onDismiss = { onAction(ProfileEditUiAction.DismissRelationSheet) }
        )
    }
}

/** A new National ID. The current one is never shown here, so the field starts empty. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NidSheet(state: ProfileEditUiState, onAction: (ProfileEditUiAction) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = { onAction(ProfileEditUiAction.DismissNidSheet) },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = DesignTokens.SheetShape,
        containerColor = MaterialTheme.colorScheme.background,
        // The sheet's own Back hides it without asking; the content's BackHandler closes it instead.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false)
    ) {
        SheetBarsFollowTheme()
        BackHandler { onAction(ProfileEditUiAction.DismissNidSheet) }
        Column(Modifier.fillMaxWidth().imePadding().padding(bottom = 24.dp)) {
            SheetBar(
                title = stringResource(R.string.my_details_nid),
                leading = { TopBarTextAction(text = stringResource(R.string.common_cancel), onClick = { onAction(ProfileEditUiAction.DismissNidSheet) }) },
                trailing = { TopBarTextAction(text = stringResource(R.string.my_details_done), onClick = { onAction(ProfileEditUiAction.ConfirmNid) }) }
            )
            Panel {
                FieldInputRow(
                    label = stringResource(R.string.my_details_nid),
                    value = state.nidDraft,
                    onValueChange = { onAction(ProfileEditUiAction.NidDraftChanged(it)) },
                    placeholder = stringResource(R.string.my_details_nid_placeholder),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                    singleLine = true,
                    autoFocus = true
                )
            }
        }
    }
}

@Composable
private fun Note(text: String, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = FundCircleType.rowDetail,
        color = color,
        modifier = modifier.padding(start = DesignTokens.PanelLabelStart, end = DesignTokens.ScreenEdge, top = 8.dp)
    )
}
