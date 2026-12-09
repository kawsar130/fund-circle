package com.fundcircle.app.presentation.screens.mydetails

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.fundcircle.app.R
import com.fundcircle.app.core.common.Clock
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.core.security.PrivacyMaskUtils
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.MemberKyc
import com.fundcircle.app.domain.model.MemberNames
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.usecase.GetMemberKycUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleUseCase
import com.fundcircle.app.domain.usecase.ObserveCurrentMemberUseCase
import com.fundcircle.app.domain.usecase.UpdateMemberKycUseCase
import com.fundcircle.app.presentation.common.BaseViewModel
import com.fundcircle.app.presentation.navigation.ScreenRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class MyDetailsViewModel @Inject constructor(
    private val getMemberKycUseCase: GetMemberKycUseCase,
    private val updateMemberKycUseCase: UpdateMemberKycUseCase,
    private val observeCircleUseCase: ObserveCircleUseCase,
    private val observeCurrentMemberUseCase: ObserveCurrentMemberUseCase,
    private val authRepository: AuthRepository,
    savedStateHandle: SavedStateHandle,
    private val clock: Clock = Clock.SYSTEM
) : BaseViewModel<MyDetailsUiState, MyDetailsUiAction, MyDetailsUiEffect>(
    MyDetailsUiState()
) {
    init {
        val fundId = savedStateHandle.toRoute<ScreenRoute.MyDetails>().fundId
        viewModelScope.launch {
            val resolvedFundId = fundId.ifBlank { null } ?: authRepository.getActiveCircleId().orEmpty()
            if (resolvedFundId.isNotBlank()) {
                loadDetails(resolvedFundId)
            } else {
                setState { copy(isLoading = false, loadError = UiText.StringResource(R.string.my_details_error_loading)) }
            }
        }
    }

    override fun onAction(action: MyDetailsUiAction) {
        when (action) {
            MyDetailsUiAction.OpenNidSheet -> setState { copy(showNidSheet = true, nidDraft = "") }
            is MyDetailsUiAction.NidDraftChanged -> setState { copy(nidDraft = nidInput(action.nid)) }
            MyDetailsUiAction.ConfirmNid -> setState {
                // An empty draft changes nothing; the stored number stays.
                if (nidDraft.isBlank()) copy(showNidSheet = false) else copy(nidNumber = nidDraft, nidDraft = "", showNidSheet = false, nidError = null)
            }
            MyDetailsUiAction.DismissNidSheet -> setState { copy(showNidSheet = false, nidDraft = "") }
            is MyDetailsUiAction.NomineeNameChanged -> setState { copy(nomineeName = action.name, nomineeNameError = null) }
            is MyDetailsUiAction.NomineePhoneChanged -> setState {
                copy(nomineePhone = nomineePhoneInput(action.phone), nomineePhoneError = null)
            }
            MyDetailsUiAction.OpenRelationSheet -> setState { copy(showRelationSheet = true) }
            is MyDetailsUiAction.SelectRelation -> setState {
                copy(nomineeRelation = action.relation, nomineeRelationError = null, showRelationSheet = false)
            }
            MyDetailsUiAction.DismissRelationSheet -> setState { copy(showRelationSheet = false) }
            MyDetailsUiAction.Save -> saveDetails()
            MyDetailsUiAction.Retry -> uiState.value.fundId.takeIf { it.isNotBlank() }?.let(::loadDetails)
            MyDetailsUiAction.NavigateBack -> sendEffect(MyDetailsUiEffect.NavigateBack)
        }
    }

    private fun loadDetails(fundId: String) {
        if (fundId.isBlank()) return
        setState { copy(fundId = fundId, isLoading = true, loadError = null, generalError = null) }

        viewModelScope.launch {
            try {
                val session = authRepository.userSession.first()
                val currentUid = session?.uid.orEmpty()

                val circle = try {
                    observeCircleUseCase(fundId).first()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }

                val member = try {
                    observeCurrentMemberUseCase(fundId, currentUid, session?.email.orEmpty()).first()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }

                // Invited members' documents are not keyed by their Auth UID.
                val memberDocId = member?.memberDocId ?: currentUid
                // A missing document comes back empty; a failure is a real error, never "not provided".
                val kyc = getMemberKycUseCase(fundId, memberDocId).getOrElse {
                    setState { copy(isLoading = false, loadError = UiText.StringResource(R.string.my_details_error_loading)) }
                    return@launch
                }
                val snapshot = DetailsSnapshot(
                    nid = kyc?.nidNumber.orEmpty().trim(),
                    nomineeName = kyc?.nomineeName.orEmpty().trim(),
                    nomineePhone = kyc?.nomineePhone.orEmpty().trim(),
                    nomineeRelation = kyc?.nomineeRelation.orEmpty().trim()
                )

                setState {
                    copy(
                        isLoading = false,
                        fundId = fundId,
                        memberDocId = memberDocId,
                        circle = circle,
                        name = member?.name?.let(MemberNames::display)?.ifBlank { null } ?: session?.displayName.orEmpty(),
                        phone = member?.phone.orEmpty(),
                        nidNumber = snapshot.nid,
                        nomineeName = snapshot.nomineeName,
                        nomineePhone = snapshot.nomineePhone,
                        nomineeRelation = snapshot.nomineeRelation,
                        loaded = snapshot
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setState { copy(isLoading = false, loadError = UiText.StringResource(R.string.my_details_error_loading)) }
            }
        }
    }

    private fun saveDetails() {
        val current = uiState.value
        if (!current.canSave) return
        val nid = current.nidNumber.trim()
        val nomineeName = current.nomineeName.trim()
        val nomineePhone = current.nomineePhone.trim()
        val relation = current.nomineeRelation.trim()

        val nidError = UiText.StringResource(R.string.my_details_error_nid)
            .takeIf { !nid.all { it.isDigit() } || nid.length !in setOf(10, 13, 17) }
        val nameError = UiText.StringResource(R.string.my_details_error_nominee_name).takeIf { nomineeName.length !in 3..100 }
        val phoneError = UiText.StringResource(R.string.my_details_error_nominee_phone)
            .takeIf { nomineePhone.length != 11 || !nomineePhone.all { it.isDigit() } }
        val relationError = UiText.StringResource(R.string.my_details_error_relationship).takeIf { relation.isBlank() }
        if (listOf(nidError, nameError, phoneError, relationError).any { it != null }) {
            setState { copy(nidError = nidError, nomineeNameError = nameError, nomineePhoneError = phoneError, nomineeRelationError = relationError) }
            return
        }

        setState { copy(isSaving = true, generalError = null) }
        val updated = MemberKyc(
            memberDocId = current.memberDocId,
            nidNumber = nid,
            maskedNid = PrivacyMaskUtils.maskNid(nid),
            nomineeName = nomineeName,
            nomineePhone = nomineePhone,
            nomineeRelation = relation,
            updatedAt = clock.now()
        )
        viewModelScope.launch {
            updateMemberKycUseCase(current.fundId, updated).fold(
                onSuccess = {
                    setState { copy(isSaving = false, loaded = DetailsSnapshot(nid, nomineeName, nomineePhone, relation)) }
                    // Back at once: the screen closes, so a message here would only delay it.
                    sendEffect(MyDetailsUiEffect.NavigateBack)
                },
                onFailure = { error -> setState { copy(isSaving = false, generalError = mapErrorToUiText(error)) } }
            )
        }
    }

    private fun mapErrorToUiText(error: Throwable): UiText = when (error) {
        is FundCircleError.Authorization -> UiText.StringResource(R.string.error_not_authorized)
        is FundCircleError.Validation.InvalidNid -> UiText.StringResource(R.string.my_details_error_nid)
        is FundCircleError.Validation.InvalidNomineeName -> UiText.StringResource(R.string.my_details_error_nominee_name)
        is FundCircleError.Validation.InvalidPhone -> UiText.StringResource(R.string.my_details_error_nominee_phone)
        is FundCircleError.Validation.InvalidNomineeRelation -> UiText.StringResource(R.string.my_details_error_relationship)
        else -> UiText.StringResource(R.string.my_details_error_save)
    }

    /** What the ID and phone fields keep of what is typed or pasted. The fields apply these too. */
    companion object {
        fun nidInput(raw: String): String = raw.filter { it.isDigit() }.take(17)
        fun nomineePhoneInput(raw: String): String = raw.filter { it.isDigit() }.take(11)
    }
}
