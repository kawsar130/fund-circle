package com.fundcircle.app.presentation.screens.create

import androidx.annotation.StringRes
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
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fundcircle.app.R
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.presentation.components.CharactersLeft
import com.fundcircle.app.presentation.components.ChoiceSheet
import com.fundcircle.app.presentation.components.FieldInputRow
import com.fundcircle.app.presentation.components.FieldRow
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.PrimaryButton
import com.fundcircle.app.presentation.components.RoundIconButton
import com.fundcircle.app.presentation.components.ScreenTitle
import com.fundcircle.app.presentation.components.StatusLine
import com.fundcircle.app.presentation.components.TopBar
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType

/** How a currency reads wherever it is named: "Taka (৳)", "US dollar ($)", "Euro (€)". */
@StringRes
fun Currency.labelRes(): Int = when (this) {
    Currency.BDT -> R.string.currency_bdt
    Currency.USD -> R.string.currency_usd
    Currency.EUR -> R.string.currency_eur
}

@Composable
fun CreateCircleRoute(
    onNavigateToDashboard: (String) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CreateCircleViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel.uiEffect) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is CreateCircleUiEffect.NavigateToDashboard -> onNavigateToDashboard(effect.fundId)
                CreateCircleUiEffect.NavigateBack -> onNavigateBack()
            }
        }
    }
    NewCircleScreen(state = state, onAction = viewModel::onAction, modifier = modifier)
}

/** New circle (spec 6.13): a name, the currency, what it is for, and Create circle. */
@Composable
fun NewCircleScreen(
    state: CreateCircleUiState,
    onAction: (CreateCircleUiAction) -> Unit,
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
                    onClick = { onAction(CreateCircleUiAction.BackClicked) }
                )
            }
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = 24.dp)
        ) {
            ScreenTitle(text = stringResource(R.string.new_circle_title))
            if (state.isOffline) {
                Box(Modifier.fillMaxWidth().padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
                    StatusLine(icon = Icons.Outlined.CloudOff, text = stringResource(R.string.home_offline))
                }
            }
            // Nothing can change while the circle is being created.
            val editable = !state.isLoading
            Panel(modifier = Modifier.padding(top = 8.dp)) {
                FieldInputRow(
                    label = stringResource(R.string.new_circle_name),
                    value = state.name,
                    onValueChange = { onAction(CreateCircleUiAction.NameChanged(it)) },
                    error = state.nameError?.asString(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                    singleLine = true,
                    enabled = editable,
                    maxLength = CreateCircleViewModel.MAX_NAME
                )
                CharactersLeft(length = state.name.length, max = CreateCircleViewModel.MAX_NAME)
                FieldRow(
                    label = stringResource(R.string.new_circle_currency),
                    value = stringResource(state.currency.labelRes()),
                    onClick = { onAction(CreateCircleUiAction.OpenCurrencySheet) },
                    showDivider = true,
                    enabled = editable
                )
                FieldInputRow(
                    label = stringResource(R.string.new_circle_what_for),
                    value = state.description,
                    onValueChange = { onAction(CreateCircleUiAction.DescriptionChanged(it)) },
                    placeholder = stringResource(R.string.new_entry_optional),
                    error = state.descriptionError?.asString(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    singleLine = true,
                    showDivider = true,
                    enabled = editable,
                    maxLength = CreateCircleViewModel.MAX_DESCRIPTION
                )
                CharactersLeft(length = state.description.length, max = CreateCircleViewModel.MAX_DESCRIPTION)
            }
            Note(stringResource(R.string.new_circle_currency_note), colors.onSurfaceVariant)
            state.generalError?.let { error ->
                Note(error.asString(), colors.error, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            }
            PrimaryButton(
                text = stringResource(if (state.isLoading) R.string.new_circle_creating else R.string.new_circle_create),
                onClick = { onAction(CreateCircleUiAction.CreateClicked) },
                enabled = state.isCreateEnabled,
                modifier = Modifier.padding(start = DesignTokens.ScreenEdge, end = DesignTokens.ScreenEdge, top = 24.dp)
            )
        }
    }

    if (state.showCurrencySheet) {
        ChoiceSheet(
            title = stringResource(R.string.new_circle_currency),
            choices = Currency.entries,
            label = { stringResource(it.labelRes()) },
            selected = state.currency,
            onChoose = { onAction(CreateCircleUiAction.CurrencySelected(it)) },
            onDismiss = { onAction(CreateCircleUiAction.DismissCurrencySheet) }
        )
    }
}

@Composable
private fun Note(text: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = FundCircleType.rowDetail,
        color = color,
        modifier = modifier.padding(start = DesignTokens.PanelLabelStart, end = DesignTokens.ScreenEdge, top = 8.dp)
    )
}
