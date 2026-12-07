package com.fundcircle.app.presentation.screens.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.fundcircle.app.R
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CircleSettingsScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val actions = mutableListOf<SettingsUiAction>()

    private val circle = FundCircle(
        id = "f1", name = "Land fund", description = null, currency = Currency.BDT, adminId = "u1", adminEmail = "a@x.com",
        memberEmails = emptyList(), memberCount = 2, totalDeposits = 0L, totalExpenses = 0L, recordedBalance = 0L,
        isLocked = false, createdAt = 1L
    )
    private val nasrin = CircleMember(
        memberDocId = "u2", memberCode = "FC-002", email = "na@x.com", name = "Nasrin Akter", role = MemberRole.MEMBER,
        status = MemberStatus.ACTIVE, totalContributed = 0L, joinedAt = 1L, lastActiveAt = 1L
    )

    private fun state(isAdmin: Boolean = true, locked: Boolean = false) = SettingsUiState(
        isLoading = false, fundId = "f1", circle = circle.copy(isLocked = locked), isAdmin = isAdmin,
        isCircleLocked = locked, activeMembers = listOf(nasrin)
    )

    private fun show(s: SettingsUiState) {
        rule.setContent { FundCircleTheme(darkTheme = false) { CircleSettingsScreen(state = s, onAction = { actions += it }) } }
    }

    private fun text(id: Int) = rule.activity.getString(id)

    @Test
    fun member_seesPanelsOneAndThree_only() {
        show(state(isAdmin = false))
        listOf(R.string.settings_my_details, R.string.settings_appearance, R.string.settings_currency, R.string.settings_leave)
            .forEach { rule.onNodeWithText(text(it)).assertExists() }
        rule.onNodeWithText(text(R.string.settings_transfer)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.settings_lock)).assertDoesNotExist()
    }

    @Test
    fun admin_seesTransferAndLock() {
        show(state())
        rule.onNodeWithText(text(R.string.settings_transfer)).performClick()
        assertThat(actions).contains(SettingsUiAction.OpenTransferSheet)
        rule.onNodeWithText(text(R.string.settings_lock)).performClick()
        assertThat(actions).contains(SettingsUiAction.OpenLockDialog)
    }

    @Test
    fun locked_saysUnlockCircle() {
        show(state(locked = true))
        rule.onNodeWithText(text(R.string.settings_unlock)).assertExists()
        rule.onNodeWithText(text(R.string.settings_lock)).assertDoesNotExist()
    }

    @Test
    fun currency_hasNoChevron_andCannotBeTapped() {
        show(state())
        rule.onNodeWithText(text(R.string.currency_bdt)).assertExists()
        val row = rule.onNodeWithText(text(R.string.settings_currency)).fetchSemanticsNode()
        assertThat(row.config.getOrNull(SemanticsActions.OnClick)).isNull()
    }

    @Test
    fun appearance_opensTheSheet() {
        show(state())
        rule.onNodeWithText(text(R.string.settings_appearance)).performClick()
        assertThat(actions).contains(SettingsUiAction.OpenAppearanceSheet)
    }

    @Test
    fun transferSheet_noCandidates_saysSo() {
        show(state().copy(activeMembers = emptyList(), showTransferSheet = true))
        rule.onNodeWithText(text(R.string.settings_transfer_none)).assertExists()
    }

    @Test
    fun transferSheet_choosingAMember_sendsChoose() {
        show(state().copy(showTransferSheet = true))
        rule.onNodeWithText("na@x.com").performClick()
        assertThat(actions).contains(SettingsUiAction.ChooseNewAdmin(nasrin))
    }

    @Test
    fun transfer_confirmNamesTheMember() {
        show(state().copy(transferTo = nasrin))
        rule.onNodeWithText(rule.activity.getString(R.string.settings_confirm_transfer_title, "Nasrin Akter")).assertExists()
        rule.onNodeWithText(text(R.string.settings_confirm_transfer_button)).performClick()
        assertThat(actions).contains(SettingsUiAction.ConfirmTransferAdmin)
    }

    @Test
    fun dialog_busy_disablesButtons() {
        show(state().copy(lockDialog = LockDialog.LOCK, isActionInProgress = true))
        rule.onNode(hasText(text(R.string.settings_lock)) and hasAnyAncestor(isDialog())).assertIsNotEnabled()
        rule.onNode(hasText(text(R.string.common_cancel)) and hasAnyAncestor(isDialog())).assertIsNotEnabled()
    }

    @Test
    fun leave_isDanger_andOpensTheDialog() {
        show(state(isAdmin = false))
        rule.onNodeWithText(text(R.string.settings_leave)).performScrollTo().performClick()
        assertThat(actions).contains(SettingsUiAction.OpenLeaveDialog)
    }

    @Test
    fun back_sendsNavigateBack() {
        show(state())
        rule.onNodeWithContentDescription(text(R.string.common_back)).performClick()
        assertThat(actions).contains(SettingsUiAction.NavigateBack)
    }

    @Test
    fun lockDialog_keepsItsTitle_whenTheCircleLocksWhileItSaves() {
        // Opened to lock; the circle's own snapshot already says locked while the write is in flight.
        show(state(locked = true).copy(lockDialog = LockDialog.LOCK, isActionInProgress = true))

        rule.onNode(hasText(rule.activity.getString(R.string.settings_confirm_lock_title)) and hasAnyAncestor(isDialog())).assertExists()
    }

    @Test
    fun lockRow_keepsItsLabel_whileTheDialogIsOpen() {
        // Opened to lock; the circle's snapshot already says locked while the write is in flight.
        show(state(locked = true).copy(lockDialog = LockDialog.LOCK, isActionInProgress = true))

        val behindTheDialog = hasAnyAncestor(isDialog()).not()
        rule.onNode(hasText(text(R.string.settings_lock)) and behindTheDialog).assertExists()
        rule.onAllNodes(hasText(text(R.string.settings_unlock)) and behindTheDialog).assertCountEquals(0)
    }

    @Test
    fun unlockRow_keepsItsLabel_whileTheUnlockDialogIsOpen() {
        show(state(locked = false).copy(lockDialog = LockDialog.UNLOCK, isActionInProgress = true))

        val behindTheDialog = hasAnyAncestor(isDialog()).not()
        rule.onNode(hasText(text(R.string.settings_unlock)) and behindTheDialog).assertExists()
    }
}
