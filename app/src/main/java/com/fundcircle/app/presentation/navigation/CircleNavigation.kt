package com.fundcircle.app.presentation.navigation

import androidx.navigation.NavController
import androidx.navigation.NavOptionsBuilder

/**
 * Back-stack moves shared by the nav graph. They keep one rule: inside a circle, system
 * Back ends at Your circles, and Back from Your circles leaves the app.
 *
 *   Your circles -> [Circle graph: Home -> circle screens (Activity, Members, Settings) -> detail screens]
 *
 * The circle's screens live in the nested `ScreenRoute.Circle` graph, whose route holds the
 * fundId. Opening a circle navigates to the graph, which starts at Home; popping its last screen
 * pops the graph too, so Back from Home still lands on Your circles.
 */
internal object CircleNavigation {

    /**
     * Cold start with a remembered circle: open its Home with Your circles underneath, so
     * Back from Home lands on Your circles instead of closing the app.
     */
    fun openRememberedCircle(navController: NavController, fundId: String) {
        navController.navigate(ScreenRoute.YourCircles) {
            popUpTo(ScreenRoute.Welcome) { inclusive = true }
        }
        openCircle(navController, fundId)
    }

    /**
     * Every way into a circle from outside it (Your circles, the create flow, launch) goes through
     * here: it opens the circle's graph, which starts at Home.
     */
    fun openCircle(
        navController: NavController,
        fundId: String,
        builder: NavOptionsBuilder.() -> Unit = {}
    ) {
        navController.navigate(ScreenRoute.Circle(fundId = fundId), builder)
    }

    /** "Switch Fund Circle": leave the circle and show Your circles alone at the root. */
    fun returnToYourCircles(navController: NavController) {
        navController.navigate(ScreenRoute.YourCircles) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }

    /** Opens Delete account once, however many times the account sheet's row was tapped. */
    fun openDeleteAccount(navController: NavController) {
        navController.navigate(ScreenRoute.DeleteAccount) { launchSingleTop = true }
    }
}
