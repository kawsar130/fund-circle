package com.fundcircle.app.presentation.screens.mydetails

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.fundcircle.app.presentation.common.CollectEffects
import com.fundcircle.app.presentation.components.ChoiceSheet
import com.fundcircle.app.presentation.components.EmptyState
import com.fundcircle.app.presentation.components.FieldInputRow
import com.fundcircle.app.presentation.components.FieldRow
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.PanelLabel
import com.fundcircle.app.presentation.components.RoundIconButton
import com.fundcircle.app.presentation.components.ScreenTitle
import com.fundcircle.app.presentation.components.ScreenWithSnackbar
import com.fundcircle.app.presentation.components.SheetBar
import com.fundcircle.app.presentation.components.SheetBarsFollowTheme
import com.fundcircle.app.presentation.components.TopBar
import com.fundcircle.app.presentation.components.TopBarTextAction
import com.fundcircle.app.presentation.components.rememberFullSheetState
import com.fundcircle.app.presentation.components.rememberScreenMessages
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType

@Composable
fun MyDetailsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MyDetailsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val messages = rememberScreenMessages()

    CollectEffects(viewModel.uiEffect) { effect ->
        when (effect) {
            MyDetailsUiEffect.NavigateBack -> onNavigateBack()
            is MyDetailsUiEffect.ShowSnackbar -> messages.show(effect.message)
        }
    }

    ScreenWithSnackbar(messages = messages, modifier = modifier) {
        MyDetailsScreen(state = state, onAction = viewModel::onAction)
    }
}

/** My details (spec 6.11): about you and your nominee. Only the ID and nominee can change here. */
@Composable
fun MyDetailsScreen(
    state: MyDetailsUiState,
    onAction: (MyDetailsUiAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val notProvided = stringResource(R.string.common_not_provided)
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
                    onClick = { onAction(MyDetailsUiAction.NavigateBack) }
                )
            },
            actions = {
                if (state.loadError == null && !state.isLoading) {
                    TopBarTextAction(
                        text = stringResource(if (state.isSaving) R.string.my_details_saving else R.string.my_details_save),
                        onClick = { onAction(MyDetailsUiAction.Save) },
                        enabled = state.canSave
                    )
                }
            }
        )
        val error = state.loadError
        when {
            error != null -> EmptyState(
                title = error.asString(),
                message = stringResource(R.string.error_check_connection),
                actionLabel = stringResource(R.string.common_try_again),
                onAction = { onAction(MyDetailsUiAction.Retry) },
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
                        onClick = { onAction(MyDetailsUiAction.OpenNidSheet) },
                        showDivider = true
                    )
                }
                Note(stringResource(R.string.my_details_privacy), colors.onSurfaceVariant)

                PanelLabel(text = stringResource(R.string.my_details_nominee))
                Panel {
                    FieldInputRow(
                        label = stringResource(R.string.my_details_name),
                        value = state.nomineeName,
                        onValueChange = { onAction(MyDetailsUiAction.NomineeNameChanged(it)) },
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
                            onAction(MyDetailsUiAction.OpenRelationSheet)
                        },
                        showDivider = true
                    )
                    FieldInputRow(
                        label = stringResource(R.string.my_details_phone),
                        value = state.nomineePhone,
                        onValueChange = { onAction(MyDetailsUiAction.NomineePhoneChanged(it)) },
                        placeholder = stringResource(R.string.common_phone_placeholder),
                        error = state.nomineePhoneError?.asString(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                        singleLine = true,
                        showDivider = true,
                        filter = MyDetailsViewModel::nomineePhoneInput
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
            onChoose = { onAction(MyDetailsUiAction.SelectRelation(it)) },
            onDismiss = { onAction(MyDetailsUiAction.DismissRelationSheet) }
        )
    }
}

/** A new National ID. The current one is never shown here, so the field starts empty. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NidSheet(state: MyDetailsUiState, onAction: (MyDetailsUiAction) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = { onAction(MyDetailsUiAction.DismissNidSheet) },
        sheetState = rememberFullSheetState(),
        shape = DesignTokens.SheetShape,
        containerColor = MaterialTheme.colorScheme.background,
        // The sheet's own Back hides it without asking; the content's BackHandler closes it instead.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false)
    ) {
        SheetBarsFollowTheme()
        BackHandler { onAction(MyDetailsUiAction.DismissNidSheet) }
        Column(Modifier.fillMaxWidth().imePadding().padding(bottom = 24.dp)) {
            SheetBar(
                title = stringResource(R.string.my_details_nid),
                leading = { TopBarTextAction(text = stringResource(R.string.common_cancel), onClick = { onAction(MyDetailsUiAction.DismissNidSheet) }) },
                trailing = { TopBarTextAction(text = stringResource(R.string.my_details_done), onClick = { onAction(MyDetailsUiAction.ConfirmNid) }) }
            )
            Panel {
                FieldInputRow(
                    label = stringResource(R.string.my_details_nid),
                    value = state.nidDraft,
                    onValueChange = { onAction(MyDetailsUiAction.NidDraftChanged(it)) },
                    placeholder = stringResource(R.string.my_details_nid_placeholder),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                    singleLine = true,
                    autoFocus = true,
                    filter = MyDetailsViewModel::nidInput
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
