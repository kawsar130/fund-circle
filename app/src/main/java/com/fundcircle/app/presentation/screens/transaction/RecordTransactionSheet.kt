package com.fundcircle.app.presentation.screens.transaction

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fundcircle.app.R
import com.fundcircle.app.core.common.DateUtils
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.MemberNames
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.presentation.common.RelativeDate
import com.fundcircle.app.presentation.common.asUiText
import com.fundcircle.app.presentation.components.AmountField
import com.fundcircle.app.presentation.components.CharactersLeft
import com.fundcircle.app.presentation.components.CheckRow
import com.fundcircle.app.presentation.components.ChipRow
import com.fundcircle.app.presentation.components.FieldInputRow
import com.fundcircle.app.presentation.components.FieldRow
import com.fundcircle.app.presentation.components.Panel
import com.fundcircle.app.presentation.components.PrimaryButton
import com.fundcircle.app.presentation.components.RoundIconButton
import com.fundcircle.app.presentation.components.SheetBar
import com.fundcircle.app.presentation.components.SheetBarsFollowTheme
import com.fundcircle.app.presentation.components.StatusLine
import com.fundcircle.app.presentation.components.TopBarTextAction
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleType
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/** The form, or one of the lists a form row opens. */
internal enum class NewEntryPage { FORM, FROM, METHOD, CATEGORY }

/** The test tag of the node that says the circle is locked; it is there, empty, before the lock. */
internal const val LOCKED_NOTICE_TAG = "lockedNotice"

internal object NewEntry {
    /** What for and Note hold at most this many characters. */
    const val MAX_TEXT = 250

    /** Paid by holds at most this many characters. */
    const val MAX_PAID_BY = 100

    /** The sheet stays while an entry is being saved, so the save is never cut short or hidden. */
    fun canDismiss(state: RecordTransactionUiState): Boolean = !state.isSubmitting

    enum class HideRequest { BackToForm, Close, Stay }

    /**
     * What Back, a tap outside or a swipe does: on a picker page it goes back to the form; on the form
     * it closes the sheet, unless an entry is being saved.
     */
    fun onHideRequest(page: NewEntryPage, canDismiss: Boolean): HideRequest = when {
        page != NewEntryPage.FORM -> HideRequest.BackToForm
        canDismiss -> HideRequest.Close
        else -> HideRequest.Stay
    }

    fun memberName(member: CircleMember): String = MemberNames.display(member.name).ifBlank { member.email }
}

/**
 * New entry (spec 6.7): the amount first, then the rows for money in or money out, and one save
 * button. After a save the sheet closes and [onSaved] gets the message for the host's snackbar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecordTransactionSheet(
    fundId: String,
    onDismiss: () -> Unit,
    onSaved: (UiText) -> Unit,
    modifier: Modifier = Modifier,
    initialMode: RecordTransactionMode = RecordTransactionMode.DEPOSIT,
    viewModel: RecordTransactionViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val canDismiss by rememberUpdatedState(NewEntry.canDismiss(state))
    var page by rememberSaveable { mutableStateOf(NewEntryPage.FORM) }
    // The number keyboard comes up once, when the sheet opens; not again after each picker page.
    var amountFocusedOnce by rememberSaveable { mutableStateOf(false) }

    // One key per opening of the sheet; rememberSaveable keeps it across rotation.
    val sheetSessionKey = rememberSaveable { UUID.randomUUID().toString() }
    LaunchedEffect(fundId, initialMode) {
        if (fundId.isNotBlank()) {
            viewModel.onAction(RecordTransactionUiAction.Initialize(fundId, initialMode, sheetSessionKey))
        }
    }
    LaunchedEffect(viewModel.uiEffect) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                is RecordTransactionUiEffect.ShowSnackbar -> onSaved(effect.message)
                RecordTransactionUiEffect.TransactionSaved -> onDismiss()
                RecordTransactionUiEffect.DismissSheet -> onDismiss()
            }
        }
    }

    val currentPage by rememberUpdatedState(page)
    ModalBottomSheet(
        // Reached only after confirmValueChange allowed the sheet to hide.
        onDismissRequest = onDismiss,
        // The sheet's own Back handling hides it without asking confirmValueChange, which would leave a
        // hidden sheet behind on a picker page or mid-save. The content's BackHandler decides instead.
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = false),
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { target ->
                if (target != SheetValue.Hidden) {
                    true
                } else {
                    when (NewEntry.onHideRequest(currentPage, canDismiss)) {
                        NewEntry.HideRequest.BackToForm -> { page = NewEntryPage.FORM; false }
                        NewEntry.HideRequest.Close -> true
                        NewEntry.HideRequest.Stay -> false
                    }
                }
            }
        ),
        shape = DesignTokens.SheetShape,
        containerColor = MaterialTheme.colorScheme.background,
        // At full height (keyboard open) the drag handle sits behind the status bar. A top margin would
        // move it, but the form then no longer fits above the keyboard and Save is cut off, so it stays.
        modifier = modifier
    ) {
        SheetBarsFollowTheme()
        NewEntryContent(
            state = state,
            page = page,
            onPage = { page = it },
            onAction = viewModel::onAction,
            onCancel = { if (canDismiss) onDismiss() },
            focusAmount = !amountFocusedOnce,
            onAmountFocused = { amountFocusedOnce = true }
        )
    }
}

@Composable
internal fun NewEntryContent(
    state: RecordTransactionUiState,
    page: NewEntryPage,
    onPage: (NewEntryPage) -> Unit,
    onAction: (RecordTransactionUiAction) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    focusAmount: Boolean = false,
    onAmountFocused: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    val openPage: (NewEntryPage) -> Unit = {
        focusManager.clearFocus()
        onPage(it)
    }
    BackHandler {
        when (NewEntry.onHideRequest(page, NewEntry.canDismiss(state))) {
            NewEntry.HideRequest.BackToForm -> onPage(NewEntryPage.FORM)
            NewEntry.HideRequest.Close -> onCancel()
            NewEntry.HideRequest.Stay -> Unit
        }
    }

    Column(
        modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        when (page) {
            NewEntryPage.FORM -> Form(state, onAction, openPage, onCancel, focusAmount, onAmountFocused)
            NewEntryPage.FROM -> ChoicePage(
                title = stringResource(R.string.entry_fact_from),
                choices = state.members,
                label = { NewEntry.memberName(it) },
                // Two members can share a name; the email tells them apart.
                detail = { it.email },
                selected = state.selectedMember,
                onChoose = { onAction(RecordTransactionUiAction.SelectMember(it)) },
                onBack = { onPage(NewEntryPage.FORM) }
            )
            NewEntryPage.METHOD -> ChoicePage(
                title = stringResource(R.string.entry_fact_method),
                choices = PaymentMethod.entries,
                label = { it.asUiText().asString() },
                selected = state.paymentMethod,
                onChoose = { onAction(RecordTransactionUiAction.SelectPaymentMethod(it)) },
                onBack = { onPage(NewEntryPage.FORM) }
            )
            NewEntryPage.CATEGORY -> ChoicePage(
                title = stringResource(R.string.entry_fact_category),
                choices = ExpenseCategory.entries,
                label = { it.asUiText().asString() },
                selected = state.category,
                onChoose = { onAction(RecordTransactionUiAction.SelectCategory(it)) },
                onBack = { onPage(NewEntryPage.FORM) }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Form(
    state: RecordTransactionUiState,
    onAction: (RecordTransactionUiAction) -> Unit,
    openPage: (NewEntryPage) -> Unit,
    onCancel: () -> Unit,
    focusAmount: Boolean,
    onAmountFocused: () -> Unit
) {
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    val amountFocus = remember { FocusRequester() }
    // The number keyboard comes up with the sheet: the amount is the first thing to enter.
    LaunchedEffect(Unit) {
        if (focusAmount) {
            runCatching { amountFocus.requestFocus() }
            onAmountFocused()
        }
    }

    SheetBar(
        title = stringResource(R.string.new_entry_title),
        leading = { TopBarTextAction(text = stringResource(R.string.common_cancel), onClick = onCancel, enabled = !state.isSubmitting) }
    )
    ChipRow(
        options = listOf(stringResource(R.string.activity_chip_money_in), stringResource(R.string.activity_chip_money_out)),
        selectedIndex = state.mode.ordinal,
        onSelect = { index -> onAction(RecordTransactionUiAction.SelectMode(RecordTransactionMode.entries[index])) },
        centered = true
    )
    AmountField(
        contentDescription = stringResource(R.string.new_entry_amount_cd),
        digits = state.amountInput,
        onDigitsChange = { onAction(RecordTransactionUiAction.UpdateAmount(it)) },
        currencySymbol = state.currency.symbol,
        focusRequester = amountFocus,
        modifier = Modifier.padding(top = 20.dp, bottom = 4.dp)
    )
    state.amountError?.let { ErrorLine(it, Modifier.padding(bottom = 8.dp), centered = true) }
    // The circle was locked while the sheet was open: say so before Save, which is now off. The node is
    // there from the start, empty, at 1dp (zero-size nodes are left out of what TalkBack gets), so the
    // sentence arriving is a change to a known live region, and is announced.
    Box(
        Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 1.dp)
            .testTag(LOCKED_NOTICE_TAG)
            // Merged only when it has the sentence: an empty merged node would be a silent TalkBack stop.
            .semantics(mergeDescendants = state.isCircleLocked) { liveRegion = LiveRegionMode.Polite },
        contentAlignment = Alignment.Center
    ) {
        if (state.isCircleLocked) {
            Box(Modifier.padding(top = 8.dp)) {
                StatusLine(icon = Icons.Outlined.Lock, text = stringResource(R.string.home_locked))
            }
        }
    }

    Panel(modifier = Modifier.padding(top = 16.dp)) {
        val optional = stringResource(R.string.new_entry_optional)
        val date = RelativeDate.format(state.dateEpochMs, System.currentTimeMillis(), TimeZone.getDefault(), Locale.getDefault()).asString()
        when (state.mode) {
            RecordTransactionMode.DEPOSIT -> {
                FieldRow(
                    label = stringResource(R.string.entry_fact_from),
                    value = state.selectedMember?.let(NewEntry::memberName),
                    placeholder = stringResource(R.string.new_entry_choose),
                    error = state.memberError?.asString(),
                    onClick = { openPage(NewEntryPage.FROM) }
                )
                DateAndMethod(state, date, onDate = { showDatePicker = true }, openPage = openPage)
                FieldInputRow(
                    label = stringResource(R.string.entry_fact_note),
                    value = state.note,
                    onValueChange = { onAction(RecordTransactionUiAction.UpdateNote(it)) },
                    placeholder = optional,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    showDivider = true,
                    maxLength = NewEntry.MAX_TEXT
                )
                CharactersLeft(length = state.note.length, max = NewEntry.MAX_TEXT)
            }
            RecordTransactionMode.EXPENSE -> {
                FieldInputRow(
                    label = stringResource(R.string.entry_fact_what_for),
                    value = state.description,
                    onValueChange = { onAction(RecordTransactionUiAction.UpdateDescription(it)) },
                    error = state.descriptionError?.asString(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                    singleLine = true,
                    maxLength = NewEntry.MAX_TEXT
                )
                CharactersLeft(length = state.description.length, max = NewEntry.MAX_TEXT)
                FieldRow(
                    label = stringResource(R.string.entry_fact_category),
                    value = state.category.asUiText().asString(),
                    onClick = { openPage(NewEntryPage.CATEGORY) },
                    showDivider = true
                )
                DateAndMethod(state, date, onDate = { showDatePicker = true }, openPage = openPage)
                FieldInputRow(
                    label = stringResource(R.string.entry_fact_paid_by),
                    value = state.paidBy,
                    onValueChange = { onAction(RecordTransactionUiAction.UpdatePaidBy(it)) },
                    placeholder = optional,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                    showDivider = true,
                    singleLine = true,
                    maxLength = NewEntry.MAX_PAID_BY
                )
                CharactersLeft(length = state.paidBy.length, max = NewEntry.MAX_PAID_BY)
            }
        }
    }
    state.generalError?.let {
        ErrorLine(
            it,
            Modifier
                .padding(start = DesignTokens.PanelLabelStart, end = DesignTokens.ScreenEdge, top = 16.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
        )
    }
    PrimaryButton(
        text = stringResource(state.saveLabel),
        onClick = { onAction(RecordTransactionUiAction.Submit) },
        enabled = !state.isSubmitting && !state.isCircleLocked,
        modifier = Modifier.padding(start = DesignTokens.ScreenEdge, end = DesignTokens.ScreenEdge, top = 24.dp)
    )

    if (showDatePicker) {
        EntryDatePicker(
            dateEpochMs = state.dateEpochMs,
            onPicked = { onAction(RecordTransactionUiAction.UpdateDate(it)) },
            onDismiss = { showDatePicker = false }
        )
    }
}

/** Date and Method sit in the same place on both sides (spec 6.7). */
@Composable
private fun DateAndMethod(state: RecordTransactionUiState, date: String, onDate: () -> Unit, openPage: (NewEntryPage) -> Unit) {
    FieldRow(
        label = stringResource(R.string.entry_fact_date),
        value = date,
        error = state.dateError?.asString(),
        onClick = onDate,
        showDivider = true
    )
    FieldRow(
        label = stringResource(R.string.entry_fact_method),
        value = state.paymentMethod.asUiText().asString(),
        onClick = { openPage(NewEntryPage.METHOD) },
        showDivider = true
    )
}

@Composable
private fun ErrorLine(message: UiText, modifier: Modifier = Modifier, centered: Boolean = false) {
    Text(
        text = message.asString(),
        style = FundCircleType.rowDetail,
        color = MaterialTheme.colorScheme.error,
        // The amount is centred, so its message is too.
        textAlign = if (centered) TextAlign.Center else TextAlign.Start,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = DesignTokens.ScreenEdge)
    )
}

/** A list of choices in place of the form, with a back arrow. Choosing one returns to the form. */
@Composable
private fun <T> ChoicePage(
    title: String,
    choices: List<T>,
    label: @Composable (T) -> String,
    selected: T?,
    onChoose: (T) -> Unit,
    onBack: () -> Unit,
    detail: ((T) -> String?)? = null
) {
    SheetBar(
        title = title,
        leading = {
            RoundIconButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.common_back),
                onClick = onBack
            )
        }
    )
    Panel {
        choices.forEachIndexed { index, choice ->
            CheckRow(
                text = label(choice),
                detail = detail?.invoke(choice),
                selected = choice == selected,
                showDivider = index > 0,
                onClick = {
                    onChoose(choice)
                    onBack()
                }
            )
        }
    }
}

/** The platform date picker; days after today cannot be picked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EntryDatePicker(dateEpochMs: Long, onPicked: (Long) -> Unit, onDismiss: () -> Unit) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = DateUtils.localEpochToDatePickerUtc(dateEpochMs),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = DateUtils.isDatePickerDateSelectable(utcTimeMillis)
        }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                pickerState.selectedDateMillis?.let { onPicked(DateUtils.datePickerUtcToLocalEpoch(it)) }
                onDismiss()
            }) { Text(stringResource(R.string.date_picker_ok)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    ) {
        DatePicker(state = pickerState)
    }
}
