package com.fundcircle.app.presentation.navigation

import androidx.navigation.NavController
import androidx.navigation.NavOptionsBuilder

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
        openCircle(navController, fundId)
    }

    /**
     * Every way into a circle from outside it (Hub, create flow, launch) goes through here.
     *
     * Tab state is saved per screen type, not per circle, so state left over from the circle
     * that was open before would otherwise be restored into this one and show (or record
     * into) the wrong circle. Forget it before entering.
     */
    fun openCircle(
        navController: NavController,
        fundId: String,
        builder: NavOptionsBuilder.() -> Unit = {}
    ) {
        forgetSavedTabs(navController)
        navController.navigate(ScreenRoute.Dashboard(fundId = fundId), builder)
    }

    /**
     * Drops the saved state of the four tabs that sit above the Dashboard. The Dashboard has
     * none of its own: it is the screen the tabs are saved relative to.
     */
    private fun forgetSavedTabs(navController: NavController) {
        navController.clearBackStack<ScreenRoute.MembersRoster>()
        navController.clearBackStack<ScreenRoute.TransactionsLedger>()
        navController.clearBackStack<ScreenRoute.Reports>()
        navController.clearBackStack<ScreenRoute.Settings>()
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
     * restoring each tab's saved state. That state belongs to the circle entered through
     * [openCircle].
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
