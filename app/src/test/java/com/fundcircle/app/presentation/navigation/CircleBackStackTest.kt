package com.fundcircle.app.presentation.navigation

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.ComposeNavigator
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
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
 * routes and empty screens, nested as in FundCircleNavHost: the circle's screens sit in the
 * `ScreenRoute.Circle` graph, whose route holds the fundId.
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
            setViewModelStore(ViewModelStore()) // the screens' ViewModels need one, as in the app
            graph = createGraph(startDestination = ScreenRoute.Welcome) {
                composable<ScreenRoute.Welcome> {}
                composable<ScreenRoute.YourCircles> {}
                composable<ScreenRoute.CreateCircle> {}
                composable<ScreenRoute.DeleteAccount> {}
                // As in FundCircleNavHost: the circle's screens live in its graph.
                navigation<ScreenRoute.Circle>(startDestination = ScreenRoute.Home) {
                    composable<ScreenRoute.Home> {}
                    composable<ScreenRoute.MembersRoster> {}
                    composable<ScreenRoute.MemberDetail> {}
                    composable<ScreenRoute.Activity> {}
                    composable<ScreenRoute.Entry> {}
                    composable<ScreenRoute.Settings> {}
                    composable<ScreenRoute.MyDetails> {}
                }
            }
        }
    }

    /** Route classes of the screens on the back stack, bottom first, ignoring the graph nodes. */
    private fun stack(): List<KClass<out ScreenRoute>> {
        val routes = listOf(
            ScreenRoute.Welcome::class, ScreenRoute.YourCircles::class, ScreenRoute.CreateCircle::class,
            ScreenRoute.Home::class, ScreenRoute.MembersRoster::class, ScreenRoute.MemberDetail::class,
            ScreenRoute.Activity::class, ScreenRoute.Entry::class, ScreenRoute.Settings::class,
            ScreenRoute.MyDetails::class
        )
        return navController.currentBackStack.value.mapNotNull { entry ->
            routes.firstOrNull { entry.destination.hasRoute(it) }
        }
    }

    /** The fundId of every circle graph on the back stack, bottom first. */
    private fun openCircleIds(): List<String> =
        navController.currentBackStack.value
            .filter { it.destination.hasRoute(ScreenRoute.Circle::class) }
            .map { it.toRoute<ScreenRoute.Circle>().fundId }

    /** What a ViewModel created on the current screen finds in its SavedStateHandle, as in circleScreen. */
    private fun currentScreenHandle(): SavedStateHandle {
        val entry = checkNotNull(navController.currentBackStackEntry)
        val circle = navController.getBackStackEntry<ScreenRoute.Circle>()
        val owner = CircleScreenViewModelOwner(entry, circleArguments(circle.arguments, entry.arguments))
        return ViewModelProvider.create(owner, owner.defaultViewModelProviderFactory, owner.defaultViewModelCreationExtras)
            .get(ProbeViewModel::class).handle
    }

    @Test
    fun rememberedCircleOnLaunch_putsYourCirclesUnderHome() {
        CircleNavigation.openRememberedCircle(navController, fundId)

        assertThat(stack()).containsExactly(ScreenRoute.YourCircles::class, ScreenRoute.Home::class).inOrder()

        assertThat(navController.popBackStack()).isTrue()
        assertThat(stack()).containsExactly(ScreenRoute.YourCircles::class)
    }

    @Test
    fun fromHome_membersThenBack_returnsHome_thenYourCircles() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        navController.navigate(ScreenRoute.MembersRoster)

        assertThat(stack()).containsExactly(
            ScreenRoute.YourCircles::class, ScreenRoute.Home::class, ScreenRoute.MembersRoster::class
        ).inOrder()

        navController.popBackStack()
        assertThat(stack().last()).isEqualTo(ScreenRoute.Home::class)
        navController.popBackStack()
        assertThat(stack()).containsExactly(ScreenRoute.YourCircles::class)
        // Back from Your circles has nowhere to go, so the activity finishes (the app closes).
        assertThat(navController.popBackStack()).isFalse()
    }

    @Test
    fun fromHome_settingsThenSwitchCircle_leavesYourCirclesAlone() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        navController.navigate(ScreenRoute.Settings)

        CircleNavigation.returnToYourCircles(navController)

        assertThat(stack()).containsExactly(ScreenRoute.YourCircles::class)
        assertThat(navController.popBackStack()).isFalse()
    }

    @Test
    fun switchFundCircle_openedFromYourCircles_alsoLeavesYourCirclesAlone() {
        // Opened from Your circles (not a remembered launch): Welcome -> Your circles -> Home -> Settings.
        navController.navigate(ScreenRoute.YourCircles) { popUpTo(ScreenRoute.Welcome) { inclusive = true } }
        CircleNavigation.openCircle(navController, fundId)
        navController.navigate(ScreenRoute.Settings)

        CircleNavigation.returnToYourCircles(navController)

        assertThat(stack()).containsExactly(ScreenRoute.YourCircles::class)
    }

    @Test
    fun openingAnotherCircleFromYourCircles_putsOnlyItsHomeAboveIt() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        navController.navigate(ScreenRoute.Activity)
        navController.popBackStack() // Activity -> Home
        navController.popBackStack() // Home -> Your circles

        CircleNavigation.openCircle(navController, otherFundId)

        assertThat(stack()).containsExactly(ScreenRoute.YourCircles::class, ScreenRoute.Home::class).inOrder()
        assertThat(openCircleIds()).containsExactly(otherFundId)
    }

    @Test
    fun circleNavigation_hasNoTabHelpers() {
        val methods = CircleNavigation::class.java.declaredMethods.map { it.name }
        assertThat(methods).doesNotContain("openCircleTab")
    }

    @Test
    fun fromActivity_entryThenBack_returnsToActivity_thenHome() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        navController.navigate(ScreenRoute.Activity)
        navController.navigate(ScreenRoute.Entry("d1", isExpense = false))

        assertThat(stack()).containsExactly(
            ScreenRoute.YourCircles::class, ScreenRoute.Home::class,
            ScreenRoute.Activity::class, ScreenRoute.Entry::class
        ).inOrder()
        navController.popBackStack()
        assertThat(stack().last()).isEqualTo(ScreenRoute.Activity::class)
        navController.popBackStack()
        assertThat(stack().last()).isEqualTo(ScreenRoute.Home::class)
    }

    @Test
    fun fromMembers_memberThenBack_returnsToMembers_thenHome() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        navController.navigate(ScreenRoute.MembersRoster)
        navController.navigate(ScreenRoute.MemberDetail("u2"))

        assertThat(stack()).containsExactly(
            ScreenRoute.YourCircles::class, ScreenRoute.Home::class,
            ScreenRoute.MembersRoster::class, ScreenRoute.MemberDetail::class
        ).inOrder()
        navController.popBackStack()
        assertThat(stack().last()).isEqualTo(ScreenRoute.MembersRoster::class)
        navController.popBackStack()
        assertThat(stack().last()).isEqualTo(ScreenRoute.Home::class)
    }

    @Test
    fun screenRoute_hasNoReports() {
        assertThat(ScreenRoute::class.sealedSubclasses.map { it.simpleName }).doesNotContain("Reports")
    }

    // The circle graph: its route holds the fundId once, and the screens inside carry only their own IDs.

    @Test
    fun openingACircle_opensItsGraph_onceWithItsFundId_startingAtHome() {
        navController.navigate(ScreenRoute.YourCircles) { popUpTo(ScreenRoute.Welcome) { inclusive = true } }

        CircleNavigation.openCircle(navController, fundId)

        assertThat(openCircleIds()).containsExactly(fundId)
        val home = checkNotNull(navController.currentBackStackEntry)
        assertThat(home.destination.hasRoute(ScreenRoute.Home::class)).isTrue()
        assertThat(home.destination.parent?.hasRoute(ScreenRoute.Circle::class)).isTrue()
    }

    @Test
    fun backFromHome_popsTheCircleGraphToo() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        navController.navigate(ScreenRoute.Settings)
        navController.navigate(ScreenRoute.MyDetails)

        navController.popBackStack() // My details -> Settings
        navController.popBackStack() // Settings -> Home
        assertThat(openCircleIds()).containsExactly(fundId)
        navController.popBackStack() // Home -> Your circles

        assertThat(stack()).containsExactly(ScreenRoute.YourCircles::class)
        assertThat(openCircleIds()).isEmpty()
    }

    @Test
    fun switchingCircle_leavesNoCircleGraphBehind() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        navController.navigate(ScreenRoute.MembersRoster)
        navController.navigate(ScreenRoute.MemberDetail("u2"))

        CircleNavigation.returnToYourCircles(navController)

        assertThat(stack()).containsExactly(ScreenRoute.YourCircles::class)
        assertThat(openCircleIds()).isEmpty()
    }

    @Test
    fun newCircle_opensItsGraphAboveYourCircles_withoutTheCreateScreen() {
        navController.navigate(ScreenRoute.YourCircles) { popUpTo(ScreenRoute.Welcome) { inclusive = true } }
        navController.navigate(ScreenRoute.CreateCircle)

        CircleNavigation.openCircle(navController, otherFundId) {
            popUpTo(ScreenRoute.YourCircles) { inclusive = false }
        }

        assertThat(stack()).containsExactly(ScreenRoute.YourCircles::class, ScreenRoute.Home::class).inOrder()
        assertThat(openCircleIds()).containsExactly(otherFundId)
    }

    @Test
    fun everyCircleScreen_readsTheCircle_andItsOwnArguments_fromItsSavedStateHandle() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        assertThat(currentScreenHandle().toRoute<ScreenRoute.Circle>().fundId).isEqualTo(fundId)

        navController.navigate(ScreenRoute.Activity)
        assertThat(currentScreenHandle().toRoute<ScreenRoute.Circle>().fundId).isEqualTo(fundId)

        navController.navigate(ScreenRoute.Entry("d1", isExpense = true))
        val entryHandle = currentScreenHandle()
        assertThat(entryHandle.toRoute<ScreenRoute.Circle>().fundId).isEqualTo(fundId)
        assertThat(entryHandle.toRoute<ScreenRoute.Entry>()).isEqualTo(ScreenRoute.Entry("d1", isExpense = true))

        navController.popBackStack() // Entry -> Activity
        navController.popBackStack() // Activity -> Home
        navController.navigate(ScreenRoute.MembersRoster)
        assertThat(currentScreenHandle().toRoute<ScreenRoute.Circle>().fundId).isEqualTo(fundId)
        navController.navigate(ScreenRoute.MemberDetail("u2"))
        val memberHandle = currentScreenHandle()
        assertThat(memberHandle.toRoute<ScreenRoute.Circle>().fundId).isEqualTo(fundId)
        assertThat(memberHandle.toRoute<ScreenRoute.MemberDetail>().memberDocId).isEqualTo("u2")

        navController.navigate(ScreenRoute.MyDetails)
        assertThat(currentScreenHandle().toRoute<ScreenRoute.Circle>().fundId).isEqualTo(fundId)

        navController.popBackStack() // My details -> Member
        navController.popBackStack() // Member -> Members
        navController.popBackStack() // Members -> Home
        navController.navigate(ScreenRoute.Settings)
        assertThat(currentScreenHandle().toRoute<ScreenRoute.Circle>().fundId).isEqualTo(fundId)
    }

    // Why circleScreen exists: Navigation gives a screen opened inside the graph only its own arguments.
    // If this starts failing after a Navigation update, circleScreen may no longer be needed.
    @Test
    fun navigationAlone_doesNotGiveAnInnerScreenTheCircle() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        navController.navigate(ScreenRoute.Activity)

        val ownArguments = checkNotNull(navController.currentBackStackEntry).arguments
        assertThat(ownArguments?.containsKey("fundId") ?: false).isFalse()
    }

    @Test
    fun aScreenInsideTheCircle_seesTheCircleItIsIn_afterAnotherCircleWasOpened() {
        CircleNavigation.openRememberedCircle(navController, fundId)
        navController.popBackStack() // Home -> Your circles
        CircleNavigation.openCircle(navController, otherFundId)
        navController.navigate(ScreenRoute.Settings)

        assertThat(currentScreenHandle().toRoute<ScreenRoute.Circle>().fundId).isEqualTo(otherFundId)
    }

    @Test
    fun onlyTheCircleRouteCarriesAFundId() {
        val withFundId = ScreenRoute::class.sealedSubclasses
            .filter { route -> route.java.declaredFields.any { it.name == "fundId" } }
        assertThat(withFundId).containsExactly(ScreenRoute.Circle::class)
    }

    // A double tap on the account sheet's Delete account stacked two Delete account screens.
    @Test
    fun deleteAccount_opensOnce_evenWhenTappedTwice() {
        navController.navigate(ScreenRoute.YourCircles)

        CircleNavigation.openDeleteAccount(navController)
        CircleNavigation.openDeleteAccount(navController)

        val deleteScreens = navController.currentBackStack.value.count { it.destination.hasRoute(ScreenRoute.DeleteAccount::class) }
        assertThat(deleteScreens).isEqualTo(1)
    }
}

/** Stands in for a screen's ViewModel: Navigation's own factory gives it the SavedStateHandle a Hilt ViewModel gets. */
class ProbeViewModel(val handle: SavedStateHandle) : ViewModel()
