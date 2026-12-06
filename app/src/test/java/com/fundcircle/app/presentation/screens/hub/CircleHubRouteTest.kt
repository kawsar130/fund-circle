package com.fundcircle.app.presentation.screens.hub

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.fundcircle.app.core.network.NetworkMonitor
import com.fundcircle.app.data.datasource.local.SessionLocalDataSource
import com.fundcircle.app.domain.model.Currency
import com.fundcircle.app.domain.model.FundCircle
import com.fundcircle.app.domain.model.UserSession
import com.fundcircle.app.domain.usecase.ObserveUserCirclesUseCase
import com.fundcircle.app.domain.usecase.SetActiveCircleUseCase
import com.fundcircle.app.domain.usecase.SignOutUseCase
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * B1: a message on screen must not hold up navigation. The effect handler used to wait on
 * showSnackbar, so a circle tapped while "You can be in up to five circles" was showing opened
 * only after the message left (about 4 s). The clock is paused here, so the message never leaves.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CircleHubRouteTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun circle(id: String) = FundCircle(
        id = id, name = "Circle $id", description = null, currency = Currency.BDT,
        adminId = "u1", adminEmail = "me@x.com", memberEmails = listOf("me@x.com"), memberCount = 1,
        totalDeposits = 0L, totalExpenses = 0L, recordedBalance = 0L, isLocked = false, createdAt = 1L
    )

    private fun viewModelAtTheCircleLimit(): CircleHubViewModel {
        val circles: ObserveUserCirclesUseCase = mockk {
            every { this@mockk.invoke() } returns flowOf((1..5).map { circle("f$it") })
        }
        val session: SessionLocalDataSource = mockk(relaxed = true) {
            every { observeUserSession() } returns flowOf(UserSession("u1", "me@x.com", "Me", null, "token"))
        }
        val setActive: SetActiveCircleUseCase = mockk { coEvery { this@mockk.invoke(any()) } returns Result.success(Unit) }
        val network: NetworkMonitor = mockk { every { isOnline } returns MutableStateFlow(true) }
        return CircleHubViewModel(circles, session, setActive, network, mockk<SignOutUseCase>(relaxed = true))
    }

    @Test
    fun aCircleTappedWhileAMessageShows_opensRightAway() {
        val viewModel = viewModelAtTheCircleLimit()
        val opened = mutableListOf<String>()
        rule.setContent {
            FundCircleTheme(darkTheme = false) {
                CircleHubRoute(onNavigateToDashboard = { opened += it }, onNavigateToCreateCircle = {}, viewModel = viewModel)
            }
        }
        rule.waitForIdle()
        // Pause the clock: the message never times out, so only a handler that doesn't wait on it
        // can get the second effect through. Drive frames by hand; waiting for idle would hang.
        rule.mainClock.autoAdvance = false

        rule.runOnUiThread { viewModel.onAction(CircleHubUiAction.CreateCircleClicked) } // At the limit: shows the message.
        rule.mainClock.advanceTimeBy(500)
        rule.runOnUiThread { viewModel.onAction(CircleHubUiAction.CircleSelected("f2")) }
        rule.mainClock.advanceTimeBy(500)

        val openedWhileTheMessageShows = rule.runOnUiThread<List<String>> { opened.toList() }
        rule.mainClock.autoAdvance = true
        assertThat(openedWhileTheMessageShows).containsExactly("f2")
    }
}
