package com.fundcircle.app.presentation.screens

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.presentation.screens.members.AddMemberContent
import com.fundcircle.app.presentation.screens.members.AddMemberUiState
import com.fundcircle.app.presentation.screens.members.MembersList
import com.fundcircle.app.presentation.screens.members.MembersRosterScreen
import com.fundcircle.app.presentation.screens.members.MembersRosterUiState
import com.fundcircle.app.presentation.screens.members.detail.MemberAction
import com.fundcircle.app.presentation.screens.members.detail.MemberDetailScreen
import com.fundcircle.app.presentation.screens.members.detail.MemberDetailUiState
import com.fundcircle.app.presentation.screens.members.detail.MemberPage
import com.fundcircle.app.presentation.screens.transaction.NewEntryContent
import com.fundcircle.app.presentation.screens.transaction.NewEntryPage
import com.fundcircle.app.presentation.screens.transaction.RecordTransactionMode
import com.fundcircle.app.presentation.screens.transaction.RecordTransactionUiState
import com.fundcircle.app.presentation.theme.DesignTokens
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.fundcircle.app.testutil.SCREENSHOTS
import com.fundcircle.app.testutil.SCREENSHOT_OPTIONS
import com.fundcircle.app.testutil.aCircle
import com.fundcircle.app.testutil.aDeposit
import com.fundcircle.app.testutil.aKyc
import com.fundcircle.app.testutil.aMember
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * New entry, Members, Member and Add member, in light and dark. Record with
 * `./gradlew :app:recordRoborazziDebug --tests '*PeopleScreenshotTest'` and compare with
 * docs/design/mockups/direction-c.html.
 */
@OptIn(ExperimentalRoborazziApi::class, ExperimentalMaterial3Api::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class PeopleScreenshotTest {

    @get:Rule
    val rule = createComposeRule()

    private val zone = TimeZone.getDefault()
    private fun at(month: Int, day: Int): Long =
        Calendar.getInstance(zone).apply { clear(); set(2026, month - 1, day, 12, 0) }.timeInMillis
    private val now = at(11, 30)

    private fun member(n: Int, name: String, status: MemberStatus = MemberStatus.ACTIVE, role: MemberRole = MemberRole.MEMBER, total: Long = 0L, deposits: Long = 0L) =
        aMember(
            memberDocId = "u$n", memberCode = "FC-00$n", email = "m$n@x.com", name = name, phone = "0171000000$n", role = role,
            status = status, totalContributed = total, depositCount = deposits, joinedAt = at(11, 2), lastActiveAt = 1L
        )

    private val members = listOf(
        member(1, "Kawsar Ahmed", role = MemberRole.ADMIN, total = 25_000L, deposits = 3L),
        member(2, "Nasrin Akter", total = 20_000L, deposits = 2L),
        member(3, "Tanvir Hasan", total = 5_000L, deposits = 1L),
        member(4, "Farhana Islam"),
        member(5, "Rahim Uddin", status = MemberStatus.PENDING),
        member(6, "Karim Mia", status = MemberStatus.LEFT, total = 10_000L, deposits = 1L)
    )

    private val circle = aCircle(
        id = "f1", name = "Land fund", description = null, currency = Currency.BDT, adminId = "u1", adminEmail = "m1@x.com",
        memberEmails = emptyList(), memberCount = 6, totalDeposits = 60_000L, totalExpenses = 0L, recordedBalance = 60_000L,
        isLocked = false, createdAt = 1L
    )

    private val membersState = MembersRosterUiState(
        isLoading = false, fundId = "f1", circle = circle, members = members, selfUid = "u1", selfEmail = "m1@x.com",
        isAdmin = true, content = MembersList.build(members, "u1", "m1@x.com", "u1", "")
    )

    private val nasrinDeposits = listOf(
        aDeposit(id = "d1", fundId = "f1", memberDocId = "u2", memberEmail = "m2@x.com", memberName = "Nasrin Akter (FC-002)",
            amount = 10_000L, depositDate = at(11, 24), paymentMethod = PaymentMethod.BANK_TRANSFER, note = null),
        aDeposit(id = "d2", fundId = "f1", memberDocId = "u2", memberEmail = "m2@x.com", memberName = "Nasrin Akter",
            amount = 10_000L, depositDate = at(11, 3), paymentMethod = PaymentMethod.CASH, note = null)
    )

    private fun memberState(target: CircleMember, isSelf: Boolean, pending: MemberAction? = null) = MemberDetailUiState(
        isLoading = false, fundId = "f1", memberDocId = target.memberDocId, circle = circle, member = target, isAdmin = true, isSelf = isSelf,
        pendingAction = pending,
        page = MemberPage.build(
            target, circle, nasrinDeposits, aKyc("u2", "1234567890", "******7890", "Rahim Uddin", "", "Brother"),
            false, true, isSelf, "m1@x.com", now, zone, Locale.UK
        )
    )

    private val newEntry = RecordTransactionUiState(
        amountInput = "5000", members = members.take(4), selectedMember = members[1], dateEpochMs = now, currency = Currency.BDT
    )

    private fun capture(name: String, dark: Boolean, content: @Composable () -> Unit) {
        rule.setContent { FundCircleTheme(darkTheme = dark) { content() } }
        rule.onRoot().captureRoboImage("$SCREENSHOTS/$name.png", roborazziOptions = SCREENSHOT_OPTIONS)
    }

    /** Sheets and dialogs open in their own window, so capture the whole screen. */
    private fun captureSheet(name: String, dark: Boolean, content: @Composable () -> Unit) {
        rule.setContent {
            FundCircleTheme(darkTheme = dark) {
                ModalBottomSheet(
                    onDismissRequest = {},
                    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                    shape = DesignTokens.SheetShape,
                    containerColor = MaterialTheme.colorScheme.background
                ) { content() }
            }
        }
        rule.waitForIdle()
        captureScreenRoboImage("$SCREENSHOTS/$name.png", roborazziOptions = SCREENSHOT_OPTIONS)
    }

    private fun captureWindow(name: String, dark: Boolean, content: @Composable () -> Unit) {
        rule.setContent { FundCircleTheme(darkTheme = dark) { content() } }
        rule.waitForIdle()
        captureScreenRoboImage("$SCREENSHOTS/$name.png", roborazziOptions = SCREENSHOT_OPTIONS)
    }

    @Test fun new_entry_in_light() = captureSheet("new_entry_in_light", false) {
        NewEntryContent(newEntry, NewEntryPage.FORM, {}, {}, {})
    }
    @Test fun new_entry_in_dark() = captureSheet("new_entry_in_dark", true) {
        NewEntryContent(newEntry, NewEntryPage.FORM, {}, {}, {})
    }
    @Test fun new_entry_out_light() = captureSheet("new_entry_out_light", false) {
        NewEntryContent(newEntry.copy(mode = RecordTransactionMode.EXPENSE, description = "Land survey fee"), NewEntryPage.FORM, {}, {}, {})
    }
    @Test fun new_entry_out_dark() = captureSheet("new_entry_out_dark", true) {
        NewEntryContent(newEntry.copy(mode = RecordTransactionMode.EXPENSE), NewEntryPage.FORM, {}, {}, {})
    }
    @Test fun new_entry_errors_light() = captureSheet("new_entry_errors_light", false) {
        NewEntryContent(
            newEntry.copy(
                mode = RecordTransactionMode.EXPENSE, amountInput = "",
                amountError = UiText.StringResource(R.string.new_entry_error_amount),
                descriptionError = UiText.StringResource(R.string.new_entry_error_what_for_short),
                generalError = UiText.StringResource(R.string.error_save_failed)
            ),
            NewEntryPage.FORM, {}, {}, {}
        )
    }
    @Test fun new_entry_from_light() = captureSheet("new_entry_from_light", false) {
        NewEntryContent(newEntry, NewEntryPage.FROM, {}, {}, {})
    }

    @Test fun members_light() = capture("members_light", false) { MembersRosterScreen(state = membersState, onAction = {}) }
    @Test fun members_dark() = capture("members_dark", true) { MembersRosterScreen(state = membersState, onAction = {}) }

    @Test fun member_admin_light() = capture("member_admin_light", false) {
        MemberDetailScreen(state = memberState(members[1], isSelf = false), onAction = {})
    }
    @Test fun member_admin_dark() = capture("member_admin_dark", true) {
        MemberDetailScreen(state = memberState(members[1], isSelf = false), onAction = {})
    }
    @Test fun member_self_light() = capture("member_self_light", false) {
        MemberDetailScreen(state = memberState(members[0], isSelf = true), onAction = {})
    }
    @Test fun member_deactivate_dialog_light() = captureWindow("member_deactivate_dialog_light", false) {
        MemberDetailScreen(state = memberState(members[1], isSelf = false, pending = MemberAction.DEACTIVATE), onAction = {})
    }

    @Test fun add_member_light() = captureSheet("add_member_light", false) {
        AddMemberContent(state = AddMemberUiState(fundId = "f1", name = "Salma Begum"), onAction = {}, onCancel = {})
    }
    @Test fun add_member_dark() = captureSheet("add_member_dark", true) {
        AddMemberContent(
            state = AddMemberUiState(fundId = "f1", phoneError = UiText.StringResource(R.string.add_member_error_phone)),
            onAction = {}, onCancel = {}
        )
    }
}
