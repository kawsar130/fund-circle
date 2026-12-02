package com.fundcircle.app.presentation.screens.transaction

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.ExpenseCategory
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.presentation.common.asUiText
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
class NewEntrySheetTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun member(id: String, name: String) = CircleMember(
        userId = id, memberId = "FC-00$id", email = "$id@x.com", name = name, role = MemberRole.MEMBER,
        status = MemberStatus.ACTIVE, totalContributed = 0L, joinedAt = 1L, lastActiveAt = 1L
    )

    private val nasrin = member("1", "Nasrin Akter")
    private val rahim = member("2", "Rahim Uddin (FC-002)")
    private val depositState = RecordTransactionUiState(members = listOf(nasrin, rahim), selectedMember = nasrin)
    private val expenseState = depositState.copy(mode = RecordTransactionMode.EXPENSE)

    private val actions = mutableListOf<RecordTransactionUiAction>()
    private var cancels = 0

    private fun show(state: RecordTransactionUiState, startPage: NewEntryPage = NewEntryPage.FORM) {
        rule.setContent {
            var page by remember { mutableStateOf(startPage) }
            FundCircleTheme(darkTheme = false) {
                NewEntryContent(
                    state = state,
                    page = page,
                    onPage = { page = it },
                    onAction = { actions += it },
                    onCancel = { cancels++ }
                )
            }
        }
    }

    private fun text(id: Int) = rule.activity.getString(id)

    private fun topOf(label: String): Float =
        rule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot.top

    @Test
    fun moneyIn_showsFromDateMethodNote() {
        show(depositState)
        val labels = listOf(R.string.entry_fact_from, R.string.entry_fact_date, R.string.entry_fact_method, R.string.entry_fact_note).map(::text)
        val tops = labels.map(::topOf)
        assertThat(tops).isInOrder()
        rule.onNodeWithText(text(R.string.new_entry_optional)).assertExists()
        rule.onNodeWithText("Nasrin Akter").assertExists()
        rule.onAllNodesWithText("*", substring = true).assertCountEquals(0)
    }

    @Test
    fun moneyOut_showsWhatForCategoryDateMethodPaidBy() {
        show(expenseState)
        val labels = listOf(
            R.string.entry_fact_what_for, R.string.entry_fact_category, R.string.entry_fact_date,
            R.string.entry_fact_method, R.string.entry_fact_paid_by
        ).map(::text)
        assertThat(labels.map(::topOf)).isInOrder()
        rule.onNodeWithText(text(R.string.entry_fact_from)).assertDoesNotExist()
    }

    @Test
    fun saveButton_saysSaveDepositOrSaveExpense() {
        show(expenseState)
        rule.onNodeWithText(text(R.string.new_entry_save_expense)).performScrollTo().performClick()
        assertThat(actions).contains(RecordTransactionUiAction.Submit)
        rule.onNodeWithText(text(R.string.new_entry_save_deposit)).assertDoesNotExist()
    }

    @Test
    fun errors_showInTheirRows() {
        show(
            depositState.copy(
                selectedMember = null,
                amountError = UiText.StringResource(R.string.new_entry_error_amount),
                memberError = UiText.StringResource(R.string.new_entry_error_member)
            )
        )
        rule.onNodeWithText(text(R.string.new_entry_error_amount)).assertExists()
        // A FieldRow's error lives on the row (read once by TalkBack), not as a separate text node.
        rule.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Error, text(R.string.new_entry_error_member))).assertExists()
    }

    @Test
    fun fromPage_choosingAMember_sendsSelectMember_andReturns() {
        show(depositState)
        rule.onNodeWithText(text(R.string.entry_fact_from)).performClick()
        rule.onNodeWithText("Rahim Uddin").performClick()
        assertThat(actions).contains(RecordTransactionUiAction.SelectMember(rahim))
        rule.onNodeWithText(text(R.string.new_entry_save_deposit)).assertExists()
    }

    @Test
    fun methodPage_choosingBankTransfer_sendsSelectPaymentMethod_andReturns() {
        show(depositState)
        rule.onNodeWithText(text(R.string.entry_fact_method)).performClick()
        rule.onNodeWithText(text(R.string.payment_method_bank_transfer)).performClick()
        assertThat(actions).contains(RecordTransactionUiAction.SelectPaymentMethod(PaymentMethod.BANK_TRANSFER))
        rule.onNodeWithText(text(R.string.new_entry_save_deposit)).assertExists()
    }

    @Test
    fun categoryPage_showsAllEightCategories() {
        show(expenseState, startPage = NewEntryPage.CATEGORY)
        assertThat(ExpenseCategory.entries).hasSize(8)
        ExpenseCategory.entries.forEach { rule.onNodeWithText(it.asUiText().asString(rule.activity)).assertExists() }
        rule.onNodeWithText(ExpenseCategory.OTHERS.asUiText().asString(rule.activity)).performClick()
        assertThat(actions).contains(RecordTransactionUiAction.SelectCategory(ExpenseCategory.OTHERS))
    }

    @Test
    fun back_onAPage_returnsToTheForm() {
        show(depositState, startPage = NewEntryPage.METHOD)
        rule.activity.onBackPressedDispatcher.onBackPressed()
        rule.waitForIdle()
        rule.onNodeWithText(text(R.string.new_entry_save_deposit)).assertExists()
        assertThat(cancels).isEqualTo(0)
    }

    @Test
    fun sheet_staysOpenWhileSaving() {
        show(depositState.copy(isSubmitting = true))
        rule.onNodeWithText(text(R.string.new_entry_save_deposit)).assertIsNotEnabled()
        rule.onNodeWithText(text(R.string.common_cancel)).assertIsNotEnabled()
        assertThat(NewEntry.canDismiss(depositState.copy(isSubmitting = true))).isFalse()
        assertThat(NewEntry.canDismiss(depositState)).isTrue()
    }

    @Test
    fun generalError_showsUnderThePanel() {
        show(depositState.copy(generalError = UiText.StringResource(R.string.new_entry_error_save)))
        val error = rule.onNodeWithText(text(R.string.new_entry_error_save)).fetchSemanticsNode().boundsInRoot.top
        assertThat(error).isGreaterThan(topOf(text(R.string.entry_fact_note)))
        rule.onNodeWithText(text(R.string.new_entry_save_deposit)).assertIsEnabled()
    }

    @Test
    fun returningFromAPage_doesNotRefocusTheAmount() {
        var focusRequests = 0
        rule.setContent {
            var page by remember { mutableStateOf(NewEntryPage.FORM) }
            var focusedOnce by remember { mutableStateOf(false) }
            FundCircleTheme(darkTheme = false) {
                NewEntryContent(
                    state = depositState,
                    page = page,
                    onPage = { page = it },
                    onAction = { actions += it },
                    onCancel = {},
                    focusAmount = !focusedOnce,
                    onAmountFocused = { focusedOnce = true; focusRequests++ }
                )
            }
        }
        rule.onNodeWithText(text(R.string.entry_fact_method)).performClick()
        rule.onNodeWithText(text(R.string.payment_method_cash)).performClick()
        rule.waitForIdle()
        rule.onNodeWithText(text(R.string.new_entry_save_deposit)).assertExists()
        assertThat(focusRequests).isEqualTo(1)
    }

    @Test
    fun fromPage_showsEachMembersEmail_soSameNamesDiffer() {
        val twin = nasrin.copy(userId = "3", email = "nasrin.dhaka@x.com")
        show(depositState.copy(members = listOf(nasrin, twin)), startPage = NewEntryPage.FROM)
        rule.onNodeWithText("1@x.com").assertExists()
        rule.onNodeWithText("nasrin.dhaka@x.com").performClick()
        assertThat(actions).contains(RecordTransactionUiAction.SelectMember(twin))
    }

    @Test
    fun hideRequest_onAPage_goesBackToTheForm_insteadOfClosing() {
        // Back, a tap outside and a swipe all ask the sheet to hide; on a picker page that means "back to the form".
        assertThat(NewEntry.onHideRequest(NewEntryPage.METHOD, canDismiss = true)).isEqualTo(NewEntry.HideRequest.BackToForm)
        assertThat(NewEntry.onHideRequest(NewEntryPage.FROM, canDismiss = false)).isEqualTo(NewEntry.HideRequest.BackToForm)
        assertThat(NewEntry.onHideRequest(NewEntryPage.FORM, canDismiss = true)).isEqualTo(NewEntry.HideRequest.Close)
        assertThat(NewEntry.onHideRequest(NewEntryPage.FORM, canDismiss = false)).isEqualTo(NewEntry.HideRequest.Stay)
    }

    @Test
    fun back_onTheForm_closesTheSheet() {
        show(depositState)
        rule.activity.onBackPressedDispatcher.onBackPressed()
        rule.waitForIdle()
        assertThat(cancels).isEqualTo(1)
    }

    @Test
    fun back_whileSaving_doesNothing() {
        show(depositState.copy(isSubmitting = true))
        rule.activity.onBackPressedDispatcher.onBackPressed()
        rule.waitForIdle()
        assertThat(cancels).isEqualTo(0)
        rule.onNodeWithText(text(R.string.new_entry_save_deposit)).assertExists()
    }

    @Test
    fun lockedCircle_saysSo_andSaveIsOff() {
        show(depositState.copy(isCircleLocked = true))

        rule.onNodeWithText(text(R.string.home_locked)).assertExists()
        rule.onNodeWithText(text(R.string.new_entry_save_deposit)).assertIsNotEnabled()
    }

    @Test
    fun aNoteNearItsLimit_showsHowManyCharactersAreLeft() {
        show(depositState.copy(note = "x".repeat(240)))

        rule.onNodeWithText(rule.activity.resources.getQuantityString(R.plurals.characters_left, 10, 10)).assertExists()
    }

    @Test
    fun aShortNote_showsNoCounter() {
        show(depositState.copy(note = "Paid at the meeting"))

        rule.onNodeWithText(rule.activity.resources.getQuantityString(R.plurals.characters_left, 231, 231)).assertDoesNotExist()
    }

    @Test
    fun theLockedNotice_isCentred_likeTheAmount() {
        show(depositState.copy(isCircleLocked = true))

        val notice = rule.onNodeWithText(text(R.string.home_locked), useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val width = rule.onRoot().fetchSemanticsNode().boundsInRoot.width
        assertThat(kotlin.math.abs(notice.center.x - width / 2)).isLessThan(width * 0.1f)
    }

    @Test
    fun theLockedNotice_isAnnouncedWhenTheCircleLocks() {
        var state by mutableStateOf(depositState)
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                NewEntryContent(state = state, page = NewEntryPage.FORM, onPage = {}, onAction = {}, onCancel = {})
            }
        }
        fun find(view: View): View? = when {
            view.javaClass.simpleName == "AndroidComposeView" -> view
            view is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { find(view.getChildAt(it)) }
            else -> null
        }
        val provider = find(rule.activity.window.decorView)!!.accessibilityNodeProvider!!
        // Already in what TalkBack receives before the lock, so gaining the sentence is an announced change.
        val before = rule.onNodeWithTag(LOCKED_NOTICE_TAG).fetchSemanticsNode().id
        val empty = provider.createAccessibilityNodeInfo(before)!!
        // Empty, it is no stop for TalkBack's swipe.
        assertThat(empty.isScreenReaderFocusable).isFalse()

        state = depositState.copy(isCircleLocked = true)
        rule.waitForIdle()

        // The same live-region node TalkBack already knows gains the sentence as its child, which
        // TalkBack reads it from.
        val id = rule.onNodeWithTag(LOCKED_NOTICE_TAG).fetchSemanticsNode().id
        assertThat(id).isEqualTo(before)
        val info = provider.createAccessibilityNodeInfo(id)!!
        assertThat(info.liveRegion).isEqualTo(View.ACCESSIBILITY_LIVE_REGION_POLITE)
        assertThat(info.childCount).isEqualTo(1)
        val sentence = rule.onNodeWithText(text(R.string.home_locked), useUnmergedTree = true).fetchSemanticsNode()
        assertThat(generateSequence(sentence.parent) { it.parent }.map { it.id }.toList()).contains(id)
        assertThat(provider.createAccessibilityNodeInfo(sentence.id)!!.text?.toString()).isEqualTo(text(R.string.home_locked))
    }

    @Test
    fun aWhatForNearItsLimit_showsHowManyCharactersAreLeft() {
        show(expenseState.copy(description = "x".repeat(NewEntry.MAX_TEXT - 12)))

        rule.onNodeWithText(rule.activity.resources.getQuantityString(R.plurals.characters_left, 12, 12)).assertExists()
    }

    @Test
    fun aPaidByNearItsLimitOf100_showsHowManyCharactersAreLeft() {
        assertThat(NewEntry.MAX_PAID_BY).isEqualTo(100)
        show(expenseState.copy(paidBy = "x".repeat(95)))

        rule.onNodeWithText(rule.activity.resources.getQuantityString(R.plurals.characters_left, 5, 5)).assertExists()
    }
}
