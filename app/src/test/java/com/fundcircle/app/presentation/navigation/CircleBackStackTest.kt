package com.fundcircle.app.presentation.navigation

import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.createGraph
import androidx.navigation.testing.TestNavHostController
import androidx.navigation.toRoute
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import kotlin.reflect.KClass

/**
 * Back-stack rule: inside a circle, system Back ends at the Circle Hub, and Back from the Hub
 * leaves the app. Uses a graph with the real routes and empty screens.
 */
@RunWith(RobolectricTestRunner::class)
class CircleBackStackTest {

    private val fundId = "fund-1"
    private lateinit var navController: TestNavHostController

    @Before
    fun setUp() {
        navController = TestNavHostController(RuntimeEnvironment.getApplication()).apply {
            navigatorProvider.addNavigator(ComposeNavigator())
            graph = createGraph(startDestination = ScreenRoute.Welcome) {
                composable<ScreenRoute.Welcome> {}
                composable<ScreenRoute.CircleHub> {}
                composable<ScreenRoute.Dashboard> {}
                composable<ScreenRoute.MembersRoster> {}
                composable<ScreenRoute.TransactionsLedger> {}
                composable<ScreenRoute.Reports> {}
                composable<ScreenRoute.Settings> {}
            }
        }
    }

    /** Route classes on the back stack, bottom first, ignoring the graph node itself. */
    private fun stack(): List<KClass<out ScreenRoute>> {
        val routes = listOf(
            ScreenRoute.Welcome::class, ScreenRoute.CircleHub::class, ScreenRoute.Dashboard::class,
            ScreenRoute.MembersRoster::class, ScreenRoute.TransactionsLedger::class,
            ScreenRoute.Reports::class, ScreenRoute.Settings::class
        )
        return navController.currentBackStack.value.mapNotNull { entry ->
            routes.firstOrNull { entry.destination.hasRoute(it) }
        }
    }

    @Test
    fun rememberedCircleOnLaunch_putsTheHubUnderTheDashboard() {
        CircleNavigation.openRememberedCircle(navController, fundId)

        assertThat(stack()).containsExactly(ScreenRoute.CircleHub::class, ScreenRoute.Dashboard::class).inOrder()

        assertThat(navController.popBackStack()).isTrue()
        assertThat(stack()).containsExactly(ScreenRoute.CircleHub::class)
    }

    @Test
    fun backFromATab_goesToTheDashboard_thenTheHub() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        CircleNavigation.openCircleTab(navController, fundId, CircleNavTab.MEMBERS)
        CircleNavigation.openCircleTab(navController, fundId, CircleNavTab.TRANSACTIONS)
        CircleNavigation.openCircleTab(navController, fundId, CircleNavTab.REPORTS)

        // Switching tabs keeps only the latest tab above the Dashboard.
        assertThat(stack()).containsExactly(
            ScreenRoute.CircleHub::class, ScreenRoute.Dashboard::class, ScreenRoute.Reports::class
        ).inOrder()

        navController.popBackStack()
        assertThat(stack().last()).isEqualTo(ScreenRoute.Dashboard::class)
        navController.popBackStack()
        assertThat(stack()).containsExactly(ScreenRoute.CircleHub::class)
    }

    @Test
    fun homeTab_returnsToTheExistingDashboard() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        CircleNavigation.openCircleTab(navController, fundId, CircleNavTab.SETTINGS)
        CircleNavigation.openCircleTab(navController, fundId, CircleNavTab.HOME)

        assertThat(stack()).containsExactly(ScreenRoute.CircleHub::class, ScreenRoute.Dashboard::class).inOrder()
    }

    @Test
    fun switchFundCircle_leavesASingleHubAtTheRoot() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        CircleNavigation.openCircleTab(navController, fundId, CircleNavTab.SETTINGS)

        CircleNavigation.returnToHub(navController)

        assertThat(stack()).containsExactly(ScreenRoute.CircleHub::class)
        // Back from the Hub has nowhere to go, so the activity finishes (the app closes).
        assertThat(navController.popBackStack()).isFalse()
    }

    @Test
    fun switchFundCircle_fromTheHubPath_alsoLeavesASingleHub() {
        // Opened from the Hub (not a remembered launch): Welcome -> Hub -> Dashboard -> Settings.
        navController.navigate(ScreenRoute.CircleHub) { popUpTo(ScreenRoute.Welcome) { inclusive = true } }
        CircleNavigation.openCircle(navController, fundId)
        CircleNavigation.openCircleTab(navController, fundId, CircleNavTab.SETTINGS)

        CircleNavigation.returnToHub(navController)

        assertThat(stack()).containsExactly(ScreenRoute.CircleHub::class)
    }

    // --- Tab memory must never cross circles ---------------------------------------------

    private val otherFundId = "fund-2"

    /** Visits every tab of [fundId], which leaves saved tab state behind for each of them. */
    private fun visitEveryTab(fundId: String) {
        CircleNavTab.entries.filter { it != CircleNavTab.HOME }.forEach { tab ->
            CircleNavigation.openCircleTab(navController, fundId, tab)
        }
    }

    private fun currentEntry() = checkNotNull(navController.currentBackStackEntry)

    @Test
    fun afterSwitchFundCircle_tabsOpenForTheNewCircle() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        visitEveryTab(fundId)
        CircleNavigation.returnToHub(navController)

        CircleNavigation.openCircle(navController, otherFundId)

        CircleNavigation.openCircleTab(navController, otherFundId, CircleNavTab.MEMBERS)
        assertThat(currentEntry().toRoute<ScreenRoute.MembersRoster>().fundId).isEqualTo(otherFundId)
        CircleNavigation.openCircleTab(navController, otherFundId, CircleNavTab.TRANSACTIONS)
        assertThat(currentEntry().toRoute<ScreenRoute.TransactionsLedger>().fundId).isEqualTo(otherFundId)
        CircleNavigation.openCircleTab(navController, otherFundId, CircleNavTab.REPORTS)
        assertThat(currentEntry().toRoute<ScreenRoute.Reports>().fundId).isEqualTo(otherFundId)
        CircleNavigation.openCircleTab(navController, otherFundId, CircleNavTab.SETTINGS)
        assertThat(currentEntry().toRoute<ScreenRoute.Settings>().fundId).isEqualTo(otherFundId)
        CircleNavigation.openCircleTab(navController, otherFundId, CircleNavTab.HOME)
        assertThat(currentEntry().toRoute<ScreenRoute.Dashboard>().fundId).isEqualTo(otherFundId)
        assertThat(stack()).containsExactly(ScreenRoute.CircleHub::class, ScreenRoute.Dashboard::class).inOrder()
    }

    @Test
    fun afterBackToTheHub_tabsOpenForTheNewCircle() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        visitEveryTab(fundId)
        navController.popBackStack() // tab -> Dashboard
        navController.popBackStack() // Dashboard -> Hub

        CircleNavigation.openCircle(navController, otherFundId)

        CircleNavigation.openCircleTab(navController, otherFundId, CircleNavTab.TRANSACTIONS)
        assertThat(currentEntry().toRoute<ScreenRoute.TransactionsLedger>().fundId).isEqualTo(otherFundId)
        CircleNavigation.openCircleTab(navController, otherFundId, CircleNavTab.MEMBERS)
        assertThat(currentEntry().toRoute<ScreenRoute.MembersRoster>().fundId).isEqualTo(otherFundId)
    }

    @Test
    fun withinOneCircle_aTabStillComesBackWithItsSavedState() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        CircleNavigation.openCircleTab(navController, fundId, CircleNavTab.MEMBERS)
        val membersEntryId = currentEntry().id

        CircleNavigation.openCircleTab(navController, fundId, CircleNavTab.REPORTS)
        CircleNavigation.openCircleTab(navController, fundId, CircleNavTab.MEMBERS)

        // The same entry is restored, so its scroll position and filters come back with it.
        assertThat(currentEntry().id).isEqualTo(membersEntryId)
    }
}
