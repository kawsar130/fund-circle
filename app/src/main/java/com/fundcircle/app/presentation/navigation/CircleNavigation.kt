package com.fundcircle.app.presentation.navigation

import androidx.navigation.NavController

/**
 * Back-stack moves shared by the nav graph. They keep one rule: inside a circle, system
 * Back ends at the Circle Hub, and Back from the Hub leaves the app.
 *
 *   Hub -> Dashboard -> (one circle tab) -> detail screens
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
        navController.navigate(ScreenRoute.Dashboard(fundId = fundId))
    }

    /** "Switch Fund Circle": leave the circle and show a single Hub at the root. */
    fun returnToHub(navController: NavController) {
        navController.navigate(ScreenRoute.CircleHub) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }

    /**
     * Switches between the five circle tabs, keeping at most one tab above the Dashboard and
     * restoring each tab's saved state.
     */
    fun openCircleTab(navController: NavController, fundId: String, targetTab: CircleNavTab) {
        navController.navigate(targetTab.toRoute(fundId)) {
            popUpTo(ScreenRoute.Dashboard(fundId = fundId)) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }
}
