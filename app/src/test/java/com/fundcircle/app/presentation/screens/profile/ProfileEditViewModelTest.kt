package com.fundcircle.app.presentation.screens.profile

import androidx.lifecycle.SavedStateHandle
import androidx.navigation.testing.invoke
import app.cash.turbine.test
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.FundCircleError
import com.fundcircle.app.domain.model.MemberKyc
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.repository.AuthRepository
import com.fundcircle.app.domain.usecase.GetMemberKycUseCase
import com.fundcircle.app.domain.usecase.ObserveCircleUseCase
import com.fundcircle.app.domain.usecase.ObserveCurrentMemberUseCase
import com.fundcircle.app.domain.usecase.UpdateMemberKycUseCase
import com.fundcircle.app.presentation.navigation.ScreenRoute
import com.fundcircle.app.testutil.aCircle
import com.fundcircle.app.testutil.aKyc
import com.fundcircle.app.testutil.aMember
import com.fundcircle.app.testutil.aSession
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
/** Robolectric: the ViewModel reads its route with toRoute, which needs a real Bundle. */
@RunWith(RobolectricTestRunner::class)
class ProfileEditViewModelTest {

    private val getMemberKycUseCase: GetMemberKycUseCase = mockk(relaxed = true)
    private val updateMemberKycUseCase: UpdateMemberKycUseCase = mockk(relaxed = true)
    private val observeCircleUseCase: ObserveCircleUseCase = mockk(relaxed = true)
    private val observeCurrentMemberUseCase: ObserveCurrentMemberUseCase = mockk(relaxed = true)
    private val authRepository: AuthRepository = mockk(relaxed = true)

    private val testDispatcher = StandardTestDispatcher()
    private val fundId = "fund-test-101"
    private val userId = "usr-1"

    private val sampleSession = aSession(
        uid = userId,
        email = "rahim@example.com",
        displayName = "Rahim Uddin",
        photoUrl = null,
        idToken = "token",
        activeCircleId = fundId
    )

    private val sampleCircle = aCircle(
        id = fundId,
        name = "Green Valley Pool",
        description = null,
        currency = Currency.BDT,
        adminId = "admin-1",
        adminEmail = "admin@example.com",
        memberEmails = listOf("admin@example.com", "rahim@example.com"),
        memberCount = 2,
        totalDeposits = 250_000L,
        totalExpenses = 0L,
        recordedBalance = 250_000L,
        isLocked = false,
        createdAt = 1000L
    )

    private val sampleMember = aMember(
        memberDocId = userId,
        memberCode = "FC-002",
        email = "rahim@example.com",
        name = "Rahim Uddin",
        phone = "01722222222",
        role = MemberRole.MEMBER,
        status = MemberStatus.ACTIVE,
        totalContributed = 250_000L,
        joinedAt = 1000L,
        lastActiveAt = 2000L
    )

    private val sampleKyc = aKyc(
        memberDocId = userId,
        nidNumber = "19882692015000123",
        maskedNid = "•••• •••• 0123",
        nomineeName = "Nasrin Akter",
        nomineePhone = "01812345678",
        nomineeRelation = "Spouse"
    )

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { authRepository.userSession } returns MutableStateFlow(sampleSession)
        coEvery { authRepository.getActiveCircleId() } returns fundId
        every { observeCircleUseCase(fundId) } returns flowOf(sampleCircle)
        every { observeCurrentMemberUseCase(fundId, userId, "rahim@example.com") } returns flowOf(sampleMember)
        coEvery { getMemberKycUseCase(fundId, userId) } returns Result.success(sampleKyc)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createViewModel(): ProfileEditViewModel {
        val savedStateHandle = SavedStateHandle(route = ScreenRoute.ProfileEdit(fundId = fundId))
        return ProfileEditViewModel(
            getMemberKycUseCase = getMemberKycUseCase,
            updateMemberKycUseCase = updateMemberKycUseCase,
            observeCircleUseCase = observeCircleUseCase,
            observeCurrentMemberUseCase = observeCurrentMemberUseCase,
            authRepository = authRepository,
            savedStateHandle = savedStateHandle
        )
    }

    private fun loaded(): ProfileEditViewModel = createViewModel().also { testDispatcher.scheduler.advanceUntilIdle() }

    @Test
    fun init_loadsDetails() = runTest {
        val state = loaded().uiState.value
        assertThat(state.isLoading).isFalse()
        assertThat(state.name).isEqualTo("Rahim Uddin")
        assertThat(state.phone).isEqualTo("01722222222")
        assertThat(state.nidNumber).isEqualTo("19882692015000123")
        assertThat(state.nomineeName).isEqualTo("Nasrin Akter")
        assertThat(state.nomineePhone).isEqualTo("01812345678")
        assertThat(state.nomineeRelation).isEqualTo("Spouse")
    }

    @Test
    fun save_offUntilSomethingChanges() = runTest {
        val viewModel = loaded()
        assertThat(viewModel.uiState.value.canSave).isFalse()

        viewModel.onAction(ProfileEditUiAction.Save)
        advanceUntilIdle()
        coVerify(exactly = 0) { updateMemberKycUseCase(any(), any()) }

        viewModel.onAction(ProfileEditUiAction.NomineeNameChanged("Nasrin Begum"))
        assertThat(viewModel.uiState.value.canSave).isTrue()
    }

    @Test
    fun save_offAgainWhenChangedBack() = runTest {
        val viewModel = loaded()
        viewModel.onAction(ProfileEditUiAction.NomineeNameChanged("Nasrin Begum"))
        viewModel.onAction(ProfileEditUiAction.NomineeNameChanged("Nasrin Akter "))
        assertThat(viewModel.uiState.value.hasChanges).isFalse()
    }

    @Test
    fun nid_untouched_savesTheStoredNumber() = runTest {
        val saved = slot<MemberKyc>()
        coEvery { updateMemberKycUseCase(fundId, capture(saved)) } returns Result.success(Unit)
        val viewModel = loaded()

        viewModel.onAction(ProfileEditUiAction.SelectRelation("Sibling"))
        viewModel.onAction(ProfileEditUiAction.Save)
        advanceUntilIdle()

        assertThat(saved.captured.nidNumber).isEqualTo("19882692015000123")
        assertThat(saved.captured.nomineeRelation).isEqualTo("Sibling")
    }

    @Test
    fun nid_confirmedDraft_replacesTheNumber() = runTest {
        val viewModel = loaded()
        viewModel.onAction(ProfileEditUiAction.OpenNidSheet)
        assertThat(viewModel.uiState.value.showNidSheet).isTrue()
        assertThat(viewModel.uiState.value.nidDraft).isEmpty()

        viewModel.onAction(ProfileEditUiAction.NidDraftChanged("1234567890"))
        viewModel.onAction(ProfileEditUiAction.ConfirmNid)

        assertThat(viewModel.uiState.value.nidNumber).isEqualTo("1234567890")
        assertThat(viewModel.uiState.value.showNidSheet).isFalse()
        assertThat(viewModel.uiState.value.canSave).isTrue()
    }

    @Test
    fun nid_draft_isDigitsOnly_max17() = runTest {
        val viewModel = loaded()
        viewModel.onAction(ProfileEditUiAction.NidDraftChanged("12-34 5678901234567890"))
        assertThat(viewModel.uiState.value.nidDraft).isEqualTo("12345678901234567")
    }

    @Test
    fun nid_dismissedSheet_keepsTheNumber() = runTest {
        val viewModel = loaded()
        viewModel.onAction(ProfileEditUiAction.OpenNidSheet)
        viewModel.onAction(ProfileEditUiAction.NidDraftChanged("1234567890"))
        viewModel.onAction(ProfileEditUiAction.DismissNidSheet)
        assertThat(viewModel.uiState.value.nidNumber).isEqualTo("19882692015000123")
    }

    @Test
    fun save_withErrors_showsEachRowsMessage_andWritesNothing() = runTest {
        coEvery { getMemberKycUseCase(fundId, userId) } returns Result.success(sampleKyc.copy(nidNumber = "", nomineeRelation = ""))
        val viewModel = loaded()
        viewModel.onAction(ProfileEditUiAction.NomineeNameChanged("A"))
        viewModel.onAction(ProfileEditUiAction.NomineePhoneChanged("123"))

        viewModel.onAction(ProfileEditUiAction.Save)
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertThat(state.nidError).isEqualTo(UiText.StringResource(R.string.my_details_error_nid))
        assertThat(state.nomineeNameError).isEqualTo(UiText.StringResource(R.string.my_details_error_nominee_name))
        assertThat(state.nomineePhoneError).isEqualTo(UiText.StringResource(R.string.my_details_error_nominee_phone))
        assertThat(state.nomineeRelationError).isEqualTo(UiText.StringResource(R.string.my_details_error_relationship))
        coVerify(exactly = 0) { updateMemberKycUseCase(any(), any()) }
    }

    @Test
    fun typing_showsNoErrorBeforeSave() = runTest {
        val viewModel = loaded()
        viewModel.onAction(ProfileEditUiAction.NomineeNameChanged("A"))
        assertThat(viewModel.uiState.value.nomineeNameError).isNull()
    }

    @Test
    fun save_failure_neverShowsRawMessage() = runTest {
        coEvery { updateMemberKycUseCase(any(), any()) } returns Result.failure(RuntimeException("PERMISSION_DENIED"))
        val viewModel = loaded()
        viewModel.onAction(ProfileEditUiAction.NomineeNameChanged("Nasrin Begum"))
        viewModel.onAction(ProfileEditUiAction.Save)
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.generalError).isEqualTo(UiText.StringResource(R.string.my_details_error_save))
        assertThat(viewModel.uiState.value.isSaving).isFalse()
    }

    @Test
    fun save_success_saysSaved_andGoesBack() = runTest {
        coEvery { updateMemberKycUseCase(fundId, any()) } returns Result.success(Unit)
        val viewModel = loaded()
        viewModel.onAction(ProfileEditUiAction.NomineeNameChanged("Nasrin Begum"))

        viewModel.uiEffect.test {
            viewModel.onAction(ProfileEditUiAction.Save)
            advanceUntilIdle()
            // Back at once: a message shown first held the screen, and Back then popped twice.
            assertThat(awaitItem()).isEqualTo(ProfileEditUiEffect.NavigateBack)
            expectNoEvents()
        }
    }

    @Test
    fun phone_comesFromTheMember_andIsNotSaved() = runTest {
        val saved = slot<MemberKyc>()
        coEvery { updateMemberKycUseCase(fundId, capture(saved)) } returns Result.success(Unit)
        val viewModel = loaded()
        viewModel.onAction(ProfileEditUiAction.NomineeNameChanged("Nasrin Begum"))
        viewModel.onAction(ProfileEditUiAction.Save)
        advanceUntilIdle()
        assertThat(saved.captured.nomineePhone).isEqualTo("01812345678")
        assertThat(viewModel.uiState.value.phone).isEqualTo("01722222222")
    }

    @Test
    fun loadFailure_setsLoadError() = runTest {
        every { authRepository.userSession } returns kotlinx.coroutines.flow.flow { throw IllegalStateException("x") }
        val viewModel = loaded()
        assertThat(viewModel.uiState.value.loadError).isEqualTo(UiText.StringResource(R.string.my_details_error_loading))
    }

    @Test
    fun nomineePhoneInput_clampedTo11Digits() = runTest {
        val viewModel = loaded()
        viewModel.onAction(ProfileEditUiAction.NomineePhoneChanged("01812345678999"))
        assertThat(viewModel.uiState.value.nomineePhone).isEqualTo("01812345678")
    }

    @Test
    fun invitedMember_loadsAndSavesKycUnderTheirMemberDocument_notTheirAuthUid() = runTest {
        val memberDocId = "invite-uuid-42"
        val invitedMember = sampleMember.copy(memberDocId = memberDocId)
        every { observeCurrentMemberUseCase(fundId, userId, "rahim@example.com") } returns flowOf(invitedMember)
        coEvery { getMemberKycUseCase(fundId, memberDocId) } returns Result.success(sampleKyc.copy(memberDocId = memberDocId))
        val savedKyc = slot<MemberKyc>()
        coEvery { updateMemberKycUseCase(fundId, capture(savedKyc)) } returns Result.success(Unit)

        val viewModel = loaded()
        assertThat(viewModel.uiState.value.memberDocId).isEqualTo(memberDocId)

        viewModel.onAction(ProfileEditUiAction.NomineeNameChanged("Nasrin Begum"))
        viewModel.onAction(ProfileEditUiAction.Save)
        advanceUntilIdle()

        assertThat(savedKyc.captured.memberDocId).isEqualTo(memberDocId)
    }

    @Test
    fun detailsLoadFailure_setsLoadError_notEmptyDetails() = runTest {
        coEvery { getMemberKycUseCase(fundId, userId) } returns Result.failure(FundCircleError.Network.OfflineNoCache)
        val viewModel = loaded()
        assertThat(viewModel.uiState.value.loadError).isEqualTo(UiText.StringResource(R.string.my_details_error_loading))
        assertThat(viewModel.uiState.value.loaded).isNull()
    }
}
