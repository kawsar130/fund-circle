package com.fundcircle.app.presentation.screens.members

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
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
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.presentation.common.CollectEffects
import com.fundcircle.app.presentation.components.FieldInputRow
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.PrimaryButton
import com.fundcircle.app.presentation.components.SheetBar
import com.fundcircle.app.presentation.components.SheetBarsFollowTheme
import com.fundcircle.app.presentation.components.TopBarTextAction
import com.fundcircle.app.presentation.components.rememberFullSheetState
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType

/** Add member (spec 6.10). After the member is added the sheet closes and [onAdded] gets the message. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMemberSheet(
    fundId: String,
    onDismiss: () -> Unit,
    onAdded: (UiText) -> Unit,
    viewModel: AddMemberViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val adding by rememberUpdatedState(state.isSubmitting)

    LaunchedEffect(fundId) { viewModel.onAction(AddMemberUiAction.Open(fundId)) }
    CollectEffects(viewModel.uiEffect) { effect ->
        when (effect) {
            is AddMemberUiEffect.MemberAdded -> {
                onAdded(effect.message)
                onDismiss()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!adding) onDismiss() },
        // While adding, the sheet stays: the result must land somewhere the admin can see it.
        sheetState = rememberFullSheetState(
            confirmValueChange = { it != SheetValue.Hidden || !adding }
        ),
        shape = DesignTokens.SheetShape,
        containerColor = MaterialTheme.colorScheme.background,
        // The sheet's own Back hides it without asking confirmValueChange, which would leave a hidden
        // sheet behind while a member is being added. The content's BackHandler decides instead.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false)
    ) {
        SheetBarsFollowTheme()
        AddMemberContent(state = state, onAction = viewModel::onAction, onCancel = { if (!adding) onDismiss() })
    }
}

@Composable
internal fun AddMemberContent(
    state: AddMemberUiState,
    onAction: (AddMemberUiAction) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var gmailFocused by remember { mutableStateOf(false) }
    BackHandler { if (!state.isSubmitting) onCancel() }
    Column(
        modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        SheetBar(
            title = stringResource(R.string.add_member_title),
            leading = { TopBarTextAction(text = stringResource(R.string.common_cancel), onClick = onCancel, enabled = !state.isSubmitting) }
        )
        Panel(modifier = Modifier.padding(top = 8.dp)) {
            FieldInputRow(
                label = stringResource(R.string.add_member_name),
                value = state.name,
                onValueChange = { onAction(AddMemberUiAction.NameChanged(it)) },
                error = state.nameError?.asString(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                singleLine = true
            )
            FieldInputRow(
                label = stringResource(R.string.add_member_gmail),
                value = state.email,
                onValueChange = { onAction(AddMemberUiAction.EmailChanged(it)) },
                error = state.emailError?.asString(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                singleLine = true,
                showDivider = true,
                modifier = Modifier.onFocusChanged { gmailFocused = it.hasFocus }
            )
            FieldInputRow(
                label = stringResource(R.string.add_member_phone),
                value = state.phone,
                onValueChange = { onAction(AddMemberUiAction.PhoneChanged(it)) },
                placeholder = stringResource(R.string.common_phone_placeholder),
                error = state.phoneError?.asString(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                singleLine = true,
                showDivider = true,
                filter = AddMemberViewModel::phoneInput
            )
        }
        if (gmailFocused) {
            Note(stringResource(R.string.add_member_gmail_hint), MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.generalError?.let { error ->
            Note(error.asString(), MaterialTheme.colorScheme.error, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        PrimaryButton(
            text = stringResource(R.string.add_member_button),
            onClick = { onAction(AddMemberUiAction.Submit) },
            enabled = !state.isSubmitting,
            modifier = Modifier.padding(start = DesignTokens.ScreenEdge, end = DesignTokens.ScreenEdge, top = 24.dp)
        )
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
