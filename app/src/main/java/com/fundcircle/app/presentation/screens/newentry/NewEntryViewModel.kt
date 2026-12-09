package com.fundcircle.app.presentation.screens.newentry

import androidx.lifecycle.viewModelScope
import com.fundcircle.app.R
import com.fundcircle.app.core.common.Clock
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.EntryDates
import com.fundcircle.app.domain.model.Expense
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.WriteStatus
import com.fundcircle.app.domain.model.normalizedEmail
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.usecase.ObserveCircleMembersUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleUseCase
import com.fundcircle.app.domain.usecase.RecordDepositUseCase
import com.fundcircle.app.domain.usecase.RecordExpenseUseCase
import com.fundcircle.app.presentation.common.AmountInput
import com.fundcircle.app.presentation.common.BaseViewModel
import com.fundcircle.app.presentation.common.limitedEdit
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

@HiltViewModel
class NewEntryViewModel @Inject constructor(
    private val observeCircleUseCase: ObserveCircleUseCase,
    private val observeCircleMembersUseCase: ObserveCircleMembersUseCase,
    private val recordDepositUseCase: RecordDepositUseCase,
    private val recordExpenseUseCase: RecordExpenseUseCase,
    private val authRepository: AuthRepository,
    private val clock: Clock = Clock.SYSTEM
) : BaseViewModel<NewEntryUiState, NewEntryUiAction, NewEntryUiEffect>(
    NewEntryUiState()
) {

    /** A sheet is not a route: the screen that opens it passes the circle in [NewEntryUiAction.Open]. */
    var fundId: String = ""
        private set

    private var circleJob: Job? = null
    private var membersJob: Job? = null
    private var lastSessionKey: String? = null

    /** Who is signed in, so "From" starts on them rather than on whoever joined first. */
    private var selfEmail: String? = null

    init {
        loadCircleAndMembers()
    }

    private fun loadCircleAndMembers() {
        if (fundId.isBlank()) return

        circleJob?.cancel()
        circleJob = viewModelScope.launch {
            observeCircleUseCase(fundId)
                .catch { /* Handled in collector */ }
                .collectLatest { circle ->
                    setState {
                        // A save refused as locked is said by the locked line once the lock arrives, and is
                        // stale once it lifts; either way the error line stops repeating it.
                        val lockChanged = circle.isLocked != isCircleLocked
                        val staleLockError = lockChanged && generalError == UiText.StringResource(R.string.common_locked)
                        copy(
                            currency = circle.currency,
                            isCircleLocked = circle.isLocked,
                            generalError = if (staleLockError) null else generalError
                        )
                    }
                }
        }

        membersJob?.cancel()
        membersJob = viewModelScope.launch {
            selfEmail = authRepository.userSession.firstOrNull()?.email
            observeCircleMembersUseCase(fundId)
                .catch { /* Handled in collector */ }
                .collectLatest { membersList ->
                    val activeMembers = membersList.filter { it.status == MemberStatus.ACTIVE }
                        .ifEmpty { membersList }
                    setState {
                        copy(
                            members = activeMembers,
                            selectedMember = selectedMember ?: activeMembers.defaultFrom()
                        )
                    }
                }
        }
    }

    /**
     * The person adding the entry, if they are in the list, else the first member. An admin who took over
     * the circle is not its first member, and their own deposit must not start under someone else's name.
     */
    private fun List<CircleMember>.defaultFrom(): CircleMember? {
        val self = selfEmail?.normalizedEmail()?.takeIf { it.isNotBlank() }
        return firstOrNull { self != null && it.email.normalizedEmail() == self } ?: firstOrNull()
    }

    override fun onAction(action: NewEntryUiAction) {
        when (action) {
            is NewEntryUiAction.Open -> {
                val isNewFund = action.fundId.isNotBlank() && action.fundId != fundId
                if (isNewFund) {
                    fundId = action.fundId
                }
                val isSameSheet = !isNewFund && action.sessionKey != null && action.sessionKey == lastSessionKey
                lastSessionKey = action.sessionKey
                // Keep input across rotation, and never reset under an in-flight save.
                if (!isSameSheet && !uiState.value.isSubmitting) {
                    val defaults = NewEntryUiState()
                    setState {
                        copy(
                            mode = action.initialMode,
                            amountInput = "",
                            dateEpochMs = clock.now(),
                            paymentMethod = defaults.paymentMethod,
                            selectedMember = members.defaultFrom(),
                            note = "",
                            category = defaults.category,
                            description = "",
                            paidBy = "",
                            amountError = null,
                            dateError = null,
                            descriptionError = null,
                            memberError = null,
                            generalError = null
                        )
                    }
                }
                if (isNewFund) {
                    loadCircleAndMembers()
                }
            }
            is NewEntryUiAction.SelectMode -> {
                setState {
                    copy(
                        mode = action.mode,
                        amountError = null,
                        dateError = null,
                        descriptionError = null,
                        memberError = null,
                        generalError = null
                    )
                }
            }
            is NewEntryUiAction.UpdateAmount -> {
                // Invariant 1: whole digits only, the same rule the amount field applies.
                setState {
                    copy(
                        amountInput = AmountInput.accept(amountInput, action.amount),
                        amountError = null
                    )
                }
            }
            is NewEntryUiAction.UpdateDate -> {
                // A future date is caught on save (spec 6.7: no message before a save attempt).
                setState { copy(dateEpochMs = action.epochMs, dateError = null) }
            }
            is NewEntryUiAction.SelectPaymentMethod -> {
                setState { copy(paymentMethod = action.method) }
            }
            is NewEntryUiAction.SelectMember -> {
                setState {
                    copy(
                        selectedMember = action.member,
                        memberError = null
                    )
                }
            }
            is NewEntryUiAction.UpdateNote -> {
                val limited = limitedEdit(uiState.value.note, action.note, NewEntry.MAX_TEXT)
                setState { copy(note = limited) }
            }
            is NewEntryUiAction.SelectCategory -> {
                setState { copy(category = action.category) }
            }
            is NewEntryUiAction.UpdateDescription -> {
                val limited = limitedEdit(uiState.value.description, action.description, NewEntry.MAX_TEXT)
                setState {
                    copy(
                        description = limited,
                        descriptionError = null
                    )
                }
            }
            is NewEntryUiAction.UpdatePaidBy -> {
                val limited = limitedEdit(uiState.value.paidBy, action.paidBy, NewEntry.MAX_PAID_BY)
                setState { copy(paidBy = limited) }
            }
            is NewEntryUiAction.Submit -> {
                handleSubmit()
            }
            is NewEntryUiAction.DismissError -> {
                setState { copy(generalError = null) }
            }
            is NewEntryUiAction.Dismiss -> {
                sendEffect(NewEntryUiEffect.DismissSheet)
            }
        }
    }

    private fun handleSubmit() {
        val currentState = uiState.value
        if (currentState.isSubmitting) return

        if (currentState.isCircleLocked) {
            setState {
                copy(generalError = UiText.StringResource(R.string.common_locked))
            }
            return
        }

        val parsedAmount = currentState.amountInput.toLongOrNull()

        var hasError = false
        var amountErr: UiText? = null
        var dateErr: UiText? = null
        var memberErr: UiText? = null
        var descErr: UiText? = null

        // Invariant 1: Whole-integer money >= 1
        if (parsedAmount == null || parsedAmount < 1L) {
            amountErr = UiText.StringResource(R.string.new_entry_error_amount)
            hasError = true
        }

        // Validate Date <= Now
        if (EntryDates.isInFuture(currentState.dateEpochMs, clock.now())) {
            dateErr = UiText.StringResource(R.string.new_entry_error_future_date)
            hasError = true
        }

        when (currentState.mode) {
            NewEntryMode.DEPOSIT -> {
                if (currentState.selectedMember == null) {
                    memberErr = UiText.StringResource(R.string.new_entry_error_member)
                    hasError = true
                }
            }
            NewEntryMode.EXPENSE -> {
                val trimmedDesc = currentState.description.trim()
                if (trimmedDesc.length < 3) {
                    descErr = UiText.StringResource(R.string.new_entry_error_what_for_short)
                    hasError = true
                } else if (trimmedDesc.length > NewEntry.MAX_TEXT) {
                    descErr = UiText.StringResource(R.string.new_entry_error_what_for_long)
                    hasError = true
                }
            }
        }

        if (hasError) {
            setState {
                copy(
                    amountError = amountErr,
                    dateError = dateErr,
                    memberError = memberErr,
                    descriptionError = descErr
                )
            }
            return
        }

        val nonNullAmount = checkNotNull(parsedAmount)

        // Mark submitting synchronously so a second tap is rejected before the coroutine runs.
        setState { copy(isSubmitting = true, generalError = null) }
        viewModelScope.launch {
            val session = authRepository.userSession.firstOrNull()

            when (currentState.mode) {
                NewEntryMode.DEPOSIT -> {
                    val member = checkNotNull(currentState.selectedMember)
                    // The plain name: the member number lives on the member, not in the name.
                    val memberDisplayName = member.name.trim().ifBlank { member.email }
                    val deposit = Deposit(
                        id = UUID.randomUUID().toString(),
                        fundId = fundId,
                        memberDocId = member.memberDocId,
                        memberEmail = member.email,
                        memberName = memberDisplayName,
                        amount = nonNullAmount,
                        depositDate = currentState.dateEpochMs,
                        paymentMethod = currentState.paymentMethod,
                        note = currentState.note.trim().takeIf { it.isNotBlank() }
                    )

                    recordDepositUseCase(fundId, deposit).fold(
                        onSuccess = { status ->
                            setState { copy(isSubmitting = false) }
                            sendEffect(NewEntryUiEffect.ShowSnackbar(savedMessage(status, R.string.new_entry_saved_deposit)))
                            sendEffect(NewEntryUiEffect.TransactionSaved)
                        },
                        onFailure = { error -> setState { copy(isSubmitting = false, generalError = saveError(error)) } }
                    )
                }
                NewEntryMode.EXPENSE -> {
                    val trimmedDesc = currentState.description.trim()
                    val expense = Expense(
                        id = UUID.randomUUID().toString(),
                        fundId = fundId,
                        amount = nonNullAmount,
                        expenseDate = currentState.dateEpochMs,
                        category = currentState.category,
                        description = trimmedDesc,
                        paymentMethod = currentState.paymentMethod,
                        paidBy = currentState.paidBy.trim().ifBlank { session?.displayName.orEmpty() },
                        createdBy = session?.uid.orEmpty(),
                        creatorEmail = session?.email.orEmpty()
                    )

                    recordExpenseUseCase(fundId, expense).fold(
                        onSuccess = { status ->
                            setState { copy(isSubmitting = false) }
                            sendEffect(NewEntryUiEffect.ShowSnackbar(savedMessage(status, R.string.new_entry_saved_expense)))
                            sendEffect(NewEntryUiEffect.TransactionSaved)
                        },
                        onFailure = { error -> setState { copy(isSubmitting = false, generalError = saveError(error)) } }
                    )
                }
            }
        }
    }

    private fun savedMessage(status: WriteStatus, syncedMessage: Int): UiText = when (status) {
        WriteStatus.SYNCED -> UiText.StringResource(syncedMessage)
        WriteStatus.PENDING_SYNC -> UiText.StringResource(R.string.new_entry_saved_pending)
    }

    /** Why a save failed; nothing when it was refused as locked and the locked line already says so. */
    private fun NewEntryUiState.saveError(error: Throwable): UiText? =
        if (error is FundCircleError.Business.CircleLocked && isCircleLocked) null else mapErrorToUiText(error)

    private fun mapErrorToUiText(error: Throwable): UiText = when (error) {
        is FundCircleError.Authorization -> UiText.StringResource(R.string.error_not_authorized)
        is FundCircleError.Business.CircleLocked -> UiText.StringResource(R.string.common_locked)
        is FundCircleError.Validation.InvalidAmount -> UiText.StringResource(R.string.new_entry_error_amount)
        is FundCircleError.Validation.FutureDateNotAllowed -> UiText.StringResource(R.string.new_entry_error_future_date)
        is FundCircleError.Validation.DescriptionTooShort -> UiText.StringResource(R.string.new_entry_error_what_for_short)
        is FundCircleError.Validation.DescriptionTooLong -> UiText.StringResource(R.string.new_entry_error_what_for_long)
        is FundCircleError.Validation.MemberRequired -> UiText.StringResource(R.string.new_entry_error_member)
        else -> UiText.StringResource(R.string.error_save_failed)
    }

}
