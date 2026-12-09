package com.fundcircle.app.presentation.screens.members.detail

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.Deposit
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.presentation.components.CHEVRON_TEST_TAG
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.fundcircle.app.testutil.aCircle
import com.fundcircle.app.testutil.aDeposit
import com.fundcircle.app.testutil.aKyc
import com.fundcircle.app.testutil.aMember
import com.google.common.truth.Truth.assertThat
import java.util.Locale
import java.util.TimeZone
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class MemberScreenTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val actions = mutableListOf<MemberDetailUiAction>()

    private val circle = aCircle(
        id = "f1", name = "Test", description = null, currency = Currency.BDT, adminId = "admin", adminEmail = "admin@x.com",
        memberEmails = emptyList(), memberCount = 2, totalDeposits = 0L, totalExpenses = 0L, recordedBalance = 0L,
        isLocked = false, createdAt = 1L
    )
    private val member = aMember(
        memberDocId = "u2", memberCode = "FC-002", email = "na@x.com", name = "Nasrin Akter", phone = "01711111111",
        role = MemberRole.MEMBER, status = MemberStatus.ACTIVE, totalContributed = 25_000L, depositCount = 3L,
        joinedAt = 1_795_000_000_000L, lastActiveAt = 1L
    )
    private val kyc = aKyc(memberDocId = "u2", nidNumber = "1234567890", maskedNid = "******7890", nomineeName = "", nomineePhone = "", nomineeRelation = "")
    private val deposit = aDeposit(
        id = "d1", fundId = "f1", memberDocId = "u2", memberEmail = "na@x.com", memberName = "Nasrin Akter",
        amount = 10_000L, depositDate = 1_795_100_000_000L, paymentMethod = PaymentMethod.CASH, note = null
    )

    private fun state(isAdmin: Boolean = true, isSelf: Boolean = false, deposits: List<Deposit> = listOf(deposit), pending: MemberAction? = null, updating: Boolean = false): MemberDetailUiState {
        val page = MemberPage.build(member, circle, deposits, kyc, false, isAdmin, isSelf, if (isSelf) "na@x.com" else "admin@x.com", 1_796_000_000_000L, TimeZone.getDefault(), Locale.UK)
        return MemberDetailUiState(
            isLoading = false, fundId = "f1", memberDocId = "u2", circle = circle, member = member, deposits = deposits,
            isAdmin = isAdmin, isSelf = isSelf, page = page, pendingAction = pending, isUpdatingStatus = updating
        )
    }

    private fun show(state: MemberDetailUiState) {
        rule.setContent { FundCircleTheme(darkTheme = false) { MemberDetailScreen(state = state, onAction = { actions += it }) } }
    }

    private fun text(id: Int) = rule.activity.getString(id)
    /** The page scrolls as one column; bring a row into view before tapping it. */
    private fun scrollTo(label: String) = rule.onNodeWithText(label).performScrollTo()
    private fun inDialog(label: String) = rule.onNode(hasText(label) and hasAnyAncestor(isDialog()))

    @Test
    fun header_showsNameSubtitleAndPaidIn() {
        show(state())
        // The name heads the page; each deposit row also names who paid.
        rule.onAllNodesWithText("Nasrin Akter").onFirst().assertExists()
        rule.onNodeWithText(text(R.string.member_paid_in)).assertExists()
        rule.onNodeWithText("3 deposits").assertExists()
        rule.onNodeWithText("Joined", substring = true).assertExists()
    }

    @Test
    fun deposits_listed_andOpenEntry() {
        show(state())
        scrollTo("+৳10,000")
        rule.onNodeWithText("+৳10,000").performClick()
        assertThat(actions).contains(MemberDetailUiAction.ClickDeposit("d1"))
    }

    @Test
    fun noDeposits_saysNoDepositsYet_once() {
        show(state(deposits = emptyList()).let { it.copy(page = it.page!!.copy(depositCount = 0L)) })
        rule.onAllNodesWithText(text(R.string.common_no_deposits)).assertCountEquals(1)
        rule.onNodeWithText(text(R.string.member_deposits)).assertDoesNotExist()
    }

    @Test
    fun myDetails_onlyForSelf() {
        show(state(isAdmin = false, isSelf = true))
        scrollTo(text(R.string.member_my_details))
        rule.onNodeWithText(text(R.string.member_my_details)).performClick()
        assertThat(actions).contains(MemberDetailUiAction.NavigateToMyDetails)
        rule.onNodeWithText(text(R.string.member_details)).assertDoesNotExist()
    }

    @Test
    fun myDetails_hiddenForOthers() {
        show(state())
        rule.onNodeWithText(text(R.string.member_my_details)).assertDoesNotExist()
    }

    @Test
    fun details_onlyForAdmin_withShowAction() {
        show(state())
        scrollTo("******7890")
        rule.onNodeWithText("******7890").assertExists()
        rule.onNodeWithText(text(R.string.member_show)).performClick()
        assertThat(actions).contains(MemberDetailUiAction.ToggleRevealNid)
        rule.onAllNodesWithText(text(R.string.common_not_provided)).assertCountEquals(3)
    }

    @Test
    fun details_hiddenForMembers() {
        show(state(isAdmin = false))
        rule.onNodeWithText(text(R.string.member_details)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.member_action_deactivate)).assertDoesNotExist()
    }

    @Test
    fun deactivate_opensDialog_andConfirmSendsConfirm() {
        show(state())
        scrollTo(text(R.string.member_action_deactivate))
        rule.onNodeWithText(text(R.string.member_action_deactivate)).performClick()
        assertThat(actions).contains(MemberDetailUiAction.RequestStatusChange(MemberAction.DEACTIVATE))
    }

    @Test
    fun dialog_confirm_sendsConfirm() {
        show(state(pending = MemberAction.DEACTIVATE))
        rule.onNodeWithText(text(R.string.member_dialog_deactivate_title)).assertExists()
        inDialog(text(R.string.member_dialog_deactivate_button)).performClick()
        assertThat(actions).contains(MemberDetailUiAction.ConfirmStatusChange)
    }

    @Test
    fun dialog_busy_disablesButtons() {
        show(state(pending = MemberAction.MARK_LEFT, updating = true))
        inDialog(text(R.string.member_dialog_left_button)).assertIsNotEnabled()
        inDialog(text(R.string.common_cancel)).assertIsNotEnabled()
    }

    @Test
    fun loadError_showsTryAgain() {
        show(MemberDetailUiState(isLoading = false, loadError = UiText.StringResource(R.string.member_error_loading)))
        rule.onNodeWithText(text(R.string.member_error_loading)).assertExists()
        rule.onNodeWithText(text(R.string.common_try_again)).performClick()
        assertThat(actions).contains(MemberDetailUiAction.Refresh)
    }

    @Test
    fun nationalIdRow_readsLabelAndValueTogether_withShowOnItsOwn() {
        show(state())
        scrollTo("******7890")

        // The label and the masked number are one stop; Show is its own button.
        rule.onNodeWithText("******7890").assert(hasText(text(R.string.member_fact_nid)))
        rule.onNodeWithText(text(R.string.member_show)).assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
    }

    @Test
    fun detailsThatFailedToLoad_sayTryAgain_notNotProvided() {
        val page = MemberPage.build(member, circle, listOf(deposit), null, false, true, false, "admin@x.com",
            1_796_000_000_000L, TimeZone.getDefault(), Locale.UK, kycFailed = true)
        show(MemberDetailUiState(isLoading = false, fundId = "f1", memberDocId = "u2", circle = circle, member = member,
            isAdmin = true, page = page, kycFailed = true))
        scrollTo(text(R.string.member_details_failed))

        rule.onNodeWithText(text(R.string.member_details_failed)).performClick()
        rule.onAllNodesWithText(text(R.string.common_not_provided)).assertCountEquals(0)
        assertThat(actions).contains(MemberDetailUiAction.RetryDetails)
    }

    @Test
    fun aMemberNotInTheCircle_isNotBlamedOnTheConnection() {
        show(MemberDetailUiState(isLoading = false, memberMissing = true, loadError = UiText.StringResource(R.string.member_error_not_found)))

        rule.onNodeWithText(text(R.string.member_error_not_found)).assertExists()
        rule.onNodeWithText(text(R.string.error_check_connection)).assertDoesNotExist()
        rule.onNodeWithText(text(R.string.common_try_again)).assertDoesNotExist()
    }

    private fun failedDetails(retrying: Boolean = false): MemberDetailUiState {
        val page = MemberPage.build(member, circle, listOf(deposit), null, false, true, false, "admin@x.com",
            1_796_000_000_000L, TimeZone.getDefault(), Locale.UK, kycFailed = true)
        return MemberDetailUiState(isLoading = false, fundId = "f1", memberDocId = "u2", circle = circle, member = member,
            isAdmin = true, page = page, kycFailed = true, kycLoading = retrying)
    }

    @Test
    fun retryingDetails_saysLoading_andCannotBeTappedAgain() {
        show(failedDetails(retrying = true))
        scrollTo(text(R.string.member_details_loading))

        rule.onNodeWithText(text(R.string.member_details_loading)).assertHasNoClickAction()
        rule.onAllNodesWithText(text(R.string.member_details_failed)).assertCountEquals(0)
    }

    @Test
    fun failedDetails_keepTheNumberAndPhone_andHideTheNationalIdAndNominee() {
        show(failedDetails())
        scrollTo(text(R.string.member_fact_phone))

        rule.onNodeWithText(text(R.string.member_fact_number)).assertExists()
        rule.onNodeWithText(text(R.string.member_fact_phone)).assertExists()
        listOf(R.string.member_fact_nid, R.string.member_fact_nominee, R.string.member_fact_relationship, R.string.member_fact_nominee_phone)
            .forEach { rule.onAllNodesWithText(text(it)).assertCountEquals(0) }
    }

    @Test
    fun theDetailsRow_staysTheSameNode_andIsALiveRegion() {
        var retrying by mutableStateOf(false)
        rule.setContent { FundCircleTheme(darkTheme = false) { MemberDetailScreen(state = failedDetails(retrying), onAction = { actions += it }) } }
        rule.onNodeWithTag(DETAILS_RETRY_TAG).performScrollTo()
        fun find(view: View): View? = when {
            view.javaClass.simpleName == "AndroidComposeView" -> view
            view is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { find(view.getChildAt(it)) }
            else -> null
        }
        val provider = find(rule.activity.window.decorView)!!.accessibilityNodeProvider!!
        val before = rule.onNodeWithTag(DETAILS_RETRY_TAG).fetchSemanticsNode().id
        assertThat(provider.createAccessibilityNodeInfo(before)!!.isClickable).isTrue()

        retrying = true
        rule.waitForIdle()

        // The same node, so TalkBack's focus stays on it and the new words are read out.
        val id = rule.onNodeWithTag(DETAILS_RETRY_TAG).fetchSemanticsNode().id
        assertThat(id).isEqualTo(before)
        val info = provider.createAccessibilityNodeInfo(id)!!
        assertThat(info.liveRegion).isEqualTo(View.ACCESSIBILITY_LIVE_REGION_POLITE)
        assertThat(info.isClickable).isFalse()
        rule.onNodeWithTag(DETAILS_RETRY_TAG).assertTextEquals(text(R.string.member_details_loading))
    }

    @Test
    fun theDetailsRow_keepsAGapBeforeItsChevron_likeOtherLinkRows() {
        show(failedDetails())
        rule.onNodeWithTag(DETAILS_RETRY_TAG).performScrollTo()

        val words = rule.onNodeWithText(text(R.string.member_details_failed), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val chevron = rule.onAllNodesWithTag(CHEVRON_TEST_TAG, useUnmergedTree = true).fetchSemanticsNodes()
            .map { it.boundsInRoot }.first { it.center.y in words.top..words.bottom }
        val gap = with(rule.density) { (chevron.left - words.right).toDp() }
        assertThat(gap.value).isAtLeast(8f)
    }
}

