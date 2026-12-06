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
 * Back-stack rule (spec section 5): a simple stack. Your circles → Home → a screen of the circle;
 * Back goes one level up, and Back from Your circles leaves the app. Uses a graph with the real
 * routes and empty screens.
 */
@RunWith(RobolectricTestRunner::class)
class CircleBackStackTest {

    private val fundId = "fund-1"
    private val otherFundId = "fund-2"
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
                composable<ScreenRoute.MemberDetail> {}
                composable<ScreenRoute.TransactionsLedger> {}
                composable<ScreenRoute.TransactionDetail> {}
                composable<ScreenRoute.Settings> {}
                composable<ScreenRoute.DeleteAccount> {}
            }
        }
    }

    /** Route classes on the back stack, bottom first, ignoring the graph node itself. */
    private fun stack(): List<KClass<out ScreenRoute>> {
        val routes = listOf(
            ScreenRoute.Welcome::class, ScreenRoute.CircleHub::class, ScreenRoute.Dashboard::class,
            ScreenRoute.MembersRoster::class, ScreenRoute.MemberDetail::class, ScreenRoute.TransactionsLedger::class,
            ScreenRoute.TransactionDetail::class, ScreenRoute.Settings::class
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
    fun fromHome_membersThenBack_returnsHome_thenHub() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        navController.navigate(ScreenRoute.MembersRoster(fundId))

        assertThat(stack()).containsExactly(
            ScreenRoute.CircleHub::class, ScreenRoute.Dashboard::class, ScreenRoute.MembersRoster::class
        ).inOrder()

        navController.popBackStack()
        assertThat(stack().last()).isEqualTo(ScreenRoute.Dashboard::class)
        navController.popBackStack()
        assertThat(stack()).containsExactly(ScreenRoute.CircleHub::class)
        // Back from Your circles has nowhere to go, so the activity finishes (the app closes).
        assertThat(navController.popBackStack()).isFalse()
    }

    @Test
    fun fromHome_settingsThenSwitchCircle_leavesASingleHub() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        navController.navigate(ScreenRoute.Settings(fundId))

        CircleNavigation.returnToHub(navController)

        assertThat(stack()).containsExactly(ScreenRoute.CircleHub::class)
        assertThat(navController.popBackStack()).isFalse()
    }

    @Test
    fun switchFundCircle_fromTheHubPath_alsoLeavesASingleHub() {
        // Opened from the Hub (not a remembered launch): Welcome -> Hub -> Dashboard -> Settings.
        navController.navigate(ScreenRoute.CircleHub) { popUpTo(ScreenRoute.Welcome) { inclusive = true } }
        CircleNavigation.openCircle(navController, fundId)
        navController.navigate(ScreenRoute.Settings(fundId))

        CircleNavigation.returnToHub(navController)

        assertThat(stack()).containsExactly(ScreenRoute.CircleHub::class)
    }

    @Test
    fun openingAnotherCircleFromTheHub_putsOnlyItsHomeAboveTheHub() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        navController.navigate(ScreenRoute.TransactionsLedger(fundId))
        navController.popBackStack() // Activity -> Home
        navController.popBackStack() // Home -> Your circles

        CircleNavigation.openCircle(navController, otherFundId)

        assertThat(stack()).containsExactly(ScreenRoute.CircleHub::class, ScreenRoute.Dashboard::class).inOrder()
        val home = checkNotNull(navController.currentBackStackEntry).toRoute<ScreenRoute.Dashboard>()
        assertThat(home.fundId).isEqualTo(otherFundId)
    }

    @Test
    fun circleNavigation_hasNoTabHelpers() {
        val methods = CircleNavigation::class.java.declaredMethods.map { it.name }
        assertThat(methods).doesNotContain("openCircleTab")
    }

    @Test
    fun fromActivity_entryThenBack_returnsToActivity_thenHome() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        navController.navigate(ScreenRoute.TransactionsLedger(fundId))
        navController.navigate(ScreenRoute.TransactionDetail(fundId, "d1", isExpense = false))

        assertThat(stack()).containsExactly(
            ScreenRoute.CircleHub::class, ScreenRoute.Dashboard::class,
            ScreenRoute.TransactionsLedger::class, ScreenRoute.TransactionDetail::class
        ).inOrder()
        navController.popBackStack()
        assertThat(stack().last()).isEqualTo(ScreenRoute.TransactionsLedger::class)
        navController.popBackStack()
        assertThat(stack().last()).isEqualTo(ScreenRoute.Dashboard::class)
    }

    @Test
    fun fromMembers_memberThenBack_returnsToMembers_thenHome() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        navController.navigate(ScreenRoute.MembersRoster(fundId))
        navController.navigate(ScreenRoute.MemberDetail(fundId, "u2"))

        assertThat(stack()).containsExactly(
            ScreenRoute.CircleHub::class, ScreenRoute.Dashboard::class,
            ScreenRoute.MembersRoster::class, ScreenRoute.MemberDetail::class
        ).inOrder()
        navController.popBackStack()
        assertThat(stack().last()).isEqualTo(ScreenRoute.MembersRoster::class)
        navController.popBackStack()
        assertThat(stack().last()).isEqualTo(ScreenRoute.Dashboard::class)
    }

    @Test
    fun screenRoute_hasNoReports() {
        assertThat(ScreenRoute::class.sealedSubclasses.map { it.simpleName }).doesNotContain("Reports")
    }

    // A double tap on the account sheet's Delete account stacked two Delete account screens.
    @Test
    fun deleteAccount_opensOnce_evenWhenTappedTwice() {
        navController.navigate(ScreenRoute.CircleHub)

        CircleNavigation.openDeleteAccount(navController)
        CircleNavigation.openDeleteAccount(navController)

        val deleteScreens = navController.currentBackStack.value.count { it.destination.hasRoute(ScreenRoute.DeleteAccount::class) }
        assertThat(deleteScreens).isEqualTo(1)
    }
}
