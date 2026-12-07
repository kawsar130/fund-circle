package com.fundcircle.app.presentation.screens.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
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
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ProfileEditViewModel @Inject constructor(
    private val getMemberKycUseCase: GetMemberKycUseCase,
    private val updateMemberKycUseCase: UpdateMemberKycUseCase,
    private val observeCircleUseCase: ObserveCircleUseCase,
    private val observeCurrentMemberUseCase: ObserveCurrentMemberUseCase,
    private val authRepository: AuthRepository,
    savedStateHandle: SavedStateHandle,
    private val clock: Clock = Clock.SYSTEM
) : BaseViewModel<ProfileEditUiState, ProfileEditUiAction, ProfileEditUiEffect>(
    ProfileEditUiState()
) {
    init {
        val fundId: String? = savedStateHandle[KEY_FUND_ID]
        viewModelScope.launch {
            val resolvedFundId = fundId?.ifBlank { null } ?: authRepository.getActiveCircleId().orEmpty()
            if (resolvedFundId.isNotBlank()) {
                loadProfile(resolvedFundId)
            } else {
                setState { copy(isLoading = false, loadError = UiText.StringResource(R.string.my_details_error_loading)) }
            }
        }
    }

    override fun onAction(action: ProfileEditUiAction) {
        when (action) {
            is ProfileEditUiAction.Init -> loadProfile(action.fundId)
            ProfileEditUiAction.OpenNidSheet -> setState { copy(showNidSheet = true, nidDraft = "") }
            is ProfileEditUiAction.NidDraftChanged -> setState { copy(nidDraft = action.nid.filter { it.isDigit() }.take(17)) }
            ProfileEditUiAction.ConfirmNid -> setState {
                // An empty draft changes nothing; the stored number stays.
                if (nidDraft.isBlank()) copy(showNidSheet = false) else copy(nidNumber = nidDraft, nidDraft = "", showNidSheet = false, nidError = null)
            }
            ProfileEditUiAction.DismissNidSheet -> setState { copy(showNidSheet = false, nidDraft = "") }
            is ProfileEditUiAction.NomineeNameChanged -> setState { copy(nomineeName = action.name, nomineeNameError = null) }
            is ProfileEditUiAction.NomineePhoneChanged -> setState {
                copy(nomineePhone = action.phone.filter { it.isDigit() }.take(11), nomineePhoneError = null)
            }
            ProfileEditUiAction.OpenRelationSheet -> setState { copy(showRelationSheet = true) }
            is ProfileEditUiAction.SelectRelation -> setState {
                copy(nomineeRelation = action.relation, nomineeRelationError = null, showRelationSheet = false)
            }
            ProfileEditUiAction.DismissRelationSheet -> setState { copy(showRelationSheet = false) }
            ProfileEditUiAction.Save -> saveProfile()
            ProfileEditUiAction.Retry -> uiState.value.fundId.takeIf { it.isNotBlank() }?.let(::loadProfile)
            ProfileEditUiAction.NavigateBack -> sendEffect(ProfileEditUiEffect.NavigateBack)
        }
    }

    private fun loadProfile(fundId: String) {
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
                val memberDocId = member?.userId ?: currentUid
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
                        userId = memberDocId,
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

    private fun saveProfile() {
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
            userId = current.userId,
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
                    sendEffect(ProfileEditUiEffect.NavigateBack)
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

    companion object {
        const val KEY_FUND_ID = "fundId"
    }
}
