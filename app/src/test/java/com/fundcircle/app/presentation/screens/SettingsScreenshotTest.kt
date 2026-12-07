package com.fundcircle.app.presentation.screens

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.fundcircle.app.R
import com.fundcircle.app.core.common.UiText
import com.fundcircle.app.domain.model.CircleMember
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.MemberRole
import com.fundcircle.app.domain.model.MemberStatus
import com.fundcircle.app.presentation.screens.auth.AuthUiState
import com.fundcircle.app.presentation.screens.auth.SignInContent
import com.fundcircle.app.presentation.screens.create.CreateCircleUiState
import com.fundcircle.app.presentation.screens.create.NewCircleScreen
import com.fundcircle.app.presentation.screens.profile.DetailsSnapshot
import com.fundcircle.app.presentation.screens.profile.MyDetailsScreen
import com.fundcircle.app.presentation.screens.profile.ProfileEditUiState
import com.fundcircle.app.presentation.screens.settings.CircleSettingsScreen
import com.fundcircle.app.presentation.screens.settings.SettingsUiState
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.fundcircle.app.testutil.SCREENSHOTS
import com.fundcircle.app.testutil.SCREENSHOT_OPTIONS
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Sign in, New circle, My details and Circle settings, with their sheets and a dialog. Record with
 * `./gradlew :app:recordRoborazziDebug --tests '*SettingsScreenshotTest'`.
 */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsScreenshotTest {

    @get:Rule
    val rule = createComposeRule()

    private val circle = FundCircle(
        id = "f1", name = "Land fund", description = null, currency = Currency.BDT, adminId = "u1", adminEmail = "a@x.com",
        memberEmails = emptyList(), memberCount = 3, totalDeposits = 0L, totalExpenses = 0L, recordedBalance = 0L,
        isLocked = false, createdAt = 1L
    )
    private fun member(n: Int, name: String) = CircleMember(
        memberDocId = "u$n", memberCode = "FC-00$n", email = "${name.substringBefore(' ').lowercase()}@gmail.com", name = name,
        role = MemberRole.MEMBER, status = MemberStatus.ACTIVE, totalContributed = 0L, joinedAt = 1L, lastActiveAt = 1L
    )
    private val settings = SettingsUiState(
        isLoading = false, fundId = "f1", circle = circle, isAdmin = true,
        activeMembers = listOf(member(2, "Nasrin Akter"), member(3, "Tanvir Hasan"))
    )
    private val details = ProfileEditUiState(
        isLoading = false, fundId = "f1", memberDocId = "u1", name = "Kawsar Ahmed", phone = "01711111111",
        nidNumber = "1988269201500", nomineeName = "Nasrin Akter", nomineePhone = "01812345678", nomineeRelation = "Spouse",
        loaded = DetailsSnapshot("1988269201500", "Nasrin Akter", "01812345678", "Spouse")
    )

    private fun capture(name: String, dark: Boolean, content: @Composable () -> Unit) {
        rule.setContent { FundCircleTheme(darkTheme = dark) { content() } }
        rule.onRoot().captureRoboImage("$SCREENSHOTS/$name.png", roborazziOptions = SCREENSHOT_OPTIONS)
    }

    /** Sheets and dialogs open in their own window, so capture the whole screen. */
    private fun captureWindow(name: String, dark: Boolean, content: @Composable () -> Unit) {
        rule.setContent { FundCircleTheme(darkTheme = dark) { content() } }
        rule.waitForIdle()
        captureScreenRoboImage("$SCREENSHOTS/$name.png", roborazziOptions = SCREENSHOT_OPTIONS)
    }

    @Test fun sign_in_light() = capture("sign_in_light", false) { SignInContent(state = AuthUiState(), onSignIn = {}) }
    @Test fun sign_in_dark() = capture("sign_in_dark", true) { SignInContent(state = AuthUiState(), onSignIn = {}) }
    @Test fun sign_in_error_light() = capture("sign_in_error_light", false) {
        SignInContent(state = AuthUiState(errorMessage = UiText.StringResource(R.string.error_no_connection)), onSignIn = {})
    }

    @Test fun new_circle_light() = capture("new_circle_light", false) { NewCircleScreen(state = CreateCircleUiState(name = "Land fund"), onAction = {}) }
    @Test fun new_circle_dark() = capture("new_circle_dark", true) { NewCircleScreen(state = CreateCircleUiState(), onAction = {}) }
    @Test fun new_circle_currency_light() = captureWindow("new_circle_currency_light", false) {
        NewCircleScreen(state = CreateCircleUiState(name = "Land fund", showCurrencySheet = true), onAction = {})
    }

    @Test fun my_details_light() = capture("my_details_light", false) { MyDetailsScreen(state = details, onAction = {}) }
    @Test fun my_details_dark() = capture("my_details_dark", true) { MyDetailsScreen(state = details.copy(nomineeName = "Nasrin Begum"), onAction = {}) }
    @Test fun my_details_nid_light() = captureWindow("my_details_nid_light", false) {
        MyDetailsScreen(state = details.copy(showNidSheet = true), onAction = {})
    }

    @Test fun settings_admin_light() = capture("settings_admin_light", false) { CircleSettingsScreen(state = settings, onAction = {}) }
    @Test fun settings_admin_dark() = capture("settings_admin_dark", true) { CircleSettingsScreen(state = settings, onAction = {}) }
    @Test fun settings_member_light() = capture("settings_member_light", false) { CircleSettingsScreen(state = settings.copy(isAdmin = false), onAction = {}) }
    @Test fun settings_transfer_light() = captureWindow("settings_transfer_light", false) {
        CircleSettingsScreen(state = settings.copy(showTransferSheet = true), onAction = {})
    }
    @Test fun settings_transfer_dark() = captureWindow("settings_transfer_dark", true) {
        CircleSettingsScreen(state = settings.copy(showTransferSheet = true), onAction = {})
    }
    @Test fun settings_lock_dialog_light() = captureWindow("settings_lock_dialog_light", false) {
        CircleSettingsScreen(state = settings.copy(lockDialog = com.fundcircle.app.presentation.screens.settings.LockDialog.LOCK), onAction = {})
    }
}
