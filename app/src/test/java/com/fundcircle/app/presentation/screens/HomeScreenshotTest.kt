package com.fundcircle.app.presentation.screens

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.PaymentMethod
import com.fundcircle.app.presentation.screens.home.HomeScreen
import com.fundcircle.app.presentation.screens.home.HomeUiState
import com.fundcircle.app.presentation.screens.home.HomeEntries
import com.fundcircle.app.presentation.screens.home.MembersLineContent
import com.fundcircle.app.presentation.screens.yourcircles.YourCirclesScreen
import com.fundcircle.app.presentation.screens.yourcircles.YourCirclesUiState
import com.fundcircle.app.presentation.screens.yourcircles.CircleListItem
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.fundcircle.app.testutil.SCREENSHOTS
import com.fundcircle.app.testutil.SCREENSHOT_OPTIONS
import com.fundcircle.app.testutil.aCircle
import com.fundcircle.app.testutil.aTransactionItem
import com.github.takahirom.roborazzi.captureRoboImage
import java.util.Calendar
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Home and Your circles with the mockup's content, in light and dark. Record with
 * `./gradlew :app:recordRoborazziDebug --tests '*HomeScreenshotTest'` and compare with
 * docs/design/mockups/direction-c.html.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class HomeScreenshotTest {

    @get:Rule
    val rule = createComposeRule()

    private fun at(day: Int, hour: Int = 12): Long =
        Calendar.getInstance().apply { clear(); set(2026, 10, day, hour, 0) }.timeInMillis

    private val now = at(30, 10)

    private val circle = aCircle(
        id = "f1", name = "Uttara land fund", description = null, currency = Currency.BDT,
        adminId = "admin", adminEmail = "ka@x.com", memberEmails = emptyList(), memberCount = 5,
        totalDeposits = 95_000L, totalExpenses = 8_500L, recordedBalance = 86_500L, isLocked = false, createdAt = 1L
    )

    private fun deposit(id: String, name: String, email: String, amount: Long, day: Int, method: PaymentMethod, reason: String? = null) =
        aTransactionItem(
            id = id, fundId = "f1", isExpense = false, title = name, amount = amount, timestamp = at(day),
            paymentMethod = method, isReversed = reason != null, reversalReason = reason, memberEmail = email, createdAt = at(day)
        )

    private fun expense(id: String, what: String, amount: Long, day: Int, paidBy: String? = null, reason: String? = null) =
        aTransactionItem(
            id = id, fundId = "f1", isExpense = true, title = what, amount = amount, timestamp = at(day),
            paymentMethod = PaymentMethod.CASH, isReversed = reason != null, reversalReason = reason, paidBy = paidBy, createdAt = at(day)
        )

    private val homeState = HomeUiState(
        isLoading = false,
        circle = circle,
        entries = HomeEntries(
            sinceLastVisit = listOf(
                deposit("d1", "Kawsar Ahmed", "ka@x.com", 5_000L, 30, PaymentMethod.CASH),
                expense("e1", "Land survey fee", 8_500L, 29, paidBy = "Rahim")
            ),
            earlier = listOf(
                deposit("d2", "Nasrin Akter", "na@x.com", 10_000L, 24, PaymentMethod.BANK_TRANSFER),
                expense("e2", "Registration fee", 2_000L, 22, reason = "entered twice")
            )
        ),
        lastVisit = at(26),
        membersLine = MembersLineContent(listOf("NA", "RU", "TH", "FI"), count = 5),
        selfEmail = "ka@x.com",
        isAdmin = true,
        now = now
    )

    private val yourCirclesState = YourCirclesUiState(
        isLoading = false,
        circles = listOf(
            CircleListItem("f1", "Uttara land fund", 5, isManagedByMe = true, isLocked = false, balance = "৳86,500"),
            CircleListItem("f2", "Family savings", 3, isManagedByMe = true, isLocked = true, balance = "৳12,000"),
            CircleListItem("f3", "Apex Capital", 2, isManagedByMe = false, isLocked = false, balance = "৳250,009")
        ),
        totalCircleCount = 3,
        accountEmail = "kawsar@example.com"
    )

    private fun capture(name: String, dark: Boolean, content: @androidx.compose.runtime.Composable () -> Unit) {
        rule.setContent { FundCircleTheme(darkTheme = dark) { content() } }
        rule.onRoot().captureRoboImage("$SCREENSHOTS/$name.png", roborazziOptions = SCREENSHOT_OPTIONS)
    }

    @Test fun home_light() = capture("home_light", dark = false) { HomeScreen(state = homeState, onAction = {}) }
    @Test fun home_dark() = capture("home_dark", dark = true) { HomeScreen(state = homeState, onAction = {}) }
    @Test fun home_empty_admin_light() = capture("home_empty_admin_light", dark = false) {
        HomeScreen(state = homeState.copy(entries = HomeEntries(), lastVisit = null), onAction = {})
    }
    @Test fun circles_light() = capture("circles_light", dark = false) { YourCirclesScreen(state = yourCirclesState, onAction = {}) }
    @Test fun circles_dark() = capture("circles_dark", dark = true) { YourCirclesScreen(state = yourCirclesState, onAction = {}) }
}
