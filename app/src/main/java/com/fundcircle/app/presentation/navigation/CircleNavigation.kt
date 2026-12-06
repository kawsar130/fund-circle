package com.fundcircle.app.presentation.navigation

import androidx.navigation.NavController
import androidx.navigation.NavOptionsBuilder

/**
 * Back-stack moves shared by the nav graph. They keep one rule: inside a circle, system
 * Back ends at the Circle Hub, and Back from the Hub leaves the app.
 *
 *   Hub -> Dashboard -> circle screens (Activity, Members, Settings) -> detail screens
 */
internal object CircleNavigation {

    /**
     * Cold start with a remembered circle: open its dashboard with the Hub underneath, so
     * Back from the dashboard lands on the Hub instead of closing the app.
     */
    fun openRememberedCircle(navController: NavController, fundId: String) {
        navController.navigate(ScreenRoute.CircleHub) {
            popUpTo(ScreenRoute.Welcome) { inclusive = true }
        }
        openCircle(navController, fundId)
    }

    /** Every way into a circle from outside it (Your circles, the create flow, launch) goes through here. */
    fun openCircle(
        navController: NavController,
        fundId: String,
        builder: NavOptionsBuilder.() -> Unit = {}
    ) {
        navController.navigate(ScreenRoute.Dashboard(fundId = fundId), builder)
    }

    /** "Switch Fund Circle": leave the circle and show a single Hub at the root. */
    fun returnToHub(navController: NavController) {
        navController.navigate(ScreenRoute.CircleHub) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }

    /** Opens Delete account once, however many times the account sheet's row was tapped. */
    fun openDeleteAccount(navController: NavController) {
        navController.navigate(ScreenRoute.DeleteAccount) { launchSingleTop = true }
    }
}
