package com.fundcircle.app.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.fundcircle.app.presentation.screens.account.DeleteAccountRoute
import com.fundcircle.app.presentation.screens.auth.AuthScreen
import com.fundcircle.app.presentation.screens.create.CreateCircleRoute
import com.fundcircle.app.presentation.screens.home.HomeRoute
import com.fundcircle.app.presentation.screens.entry.EntryRoute
import com.fundcircle.app.presentation.screens.yourcircles.YourCirclesRoute
import com.fundcircle.app.presentation.screens.activity.ActivityRoute
import com.fundcircle.app.presentation.screens.members.MembersRosterRoute
import com.fundcircle.app.presentation.screens.members.detail.MemberDetailRoute
import com.fundcircle.app.presentation.screens.mydetails.MyDetailsRoute
import com.fundcircle.app.presentation.screens.settings.SettingsRoute

/**
 * Type-safe navigation host for Fund Circle.
 */
@Composable
fun FundCircleNavHost(
    modifier: Modifier = Modifier,
    /** The app was restarted after the account was deleted: Sign in says so. */
    accountDeleted: Boolean = false,
    /** Sign in was left behind: don't say it again, even after a later sign-out. */
    onAccountDeletedSeen: () -> Unit = {},
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = ScreenRoute.Welcome,
        modifier = modifier
    ) {
        composable<ScreenRoute.Welcome> {
            AuthScreen(
                accountDeleted = accountDeleted,
                onNavigateToYourCircles = {
                    onAccountDeletedSeen()
                    navController.navigate(ScreenRoute.YourCircles) {
                        popUpTo(ScreenRoute.Welcome) { inclusive = true }
                    }
                },
                onNavigateToHome = { fundId ->
                    onAccountDeletedSeen()
                    CircleNavigation.openRememberedCircle(navController, fundId)
                }
            )
        }

        composable<ScreenRoute.YourCircles> {
            val context = LocalContext.current
            YourCirclesRoute(
                onNavigateToHome = { fundId ->
                    CircleNavigation.openCircle(navController, fundId)
                },
                onNavigateToCreateCircle = {
                    navController.navigate(ScreenRoute.CreateCircle)
                },
                // Firestore was terminated to erase its cache, so the app starts afresh on Sign in.
                onSignedOut = { restartApp(context) },
                onNavigateToDeleteAccount = { CircleNavigation.openDeleteAccount(navController) }
            )
        }

        composable<ScreenRoute.DeleteAccount> {
            val context = LocalContext.current
            DeleteAccountRoute(
                onNavigateBack = { navController.popBackStack() },
                onAccountDeleted = { restartAfterAccountDeletion(context) }
            )
        }

        composable<ScreenRoute.CreateCircle> {
            CreateCircleRoute(
                onNavigateToHome = { fundId ->
                    CircleNavigation.openCircle(navController, fundId) {
                        popUpTo(ScreenRoute.YourCircles) { inclusive = false }
                    }
                },
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // The open circle. Its route holds the fundId; the screens inside carry only their own IDs.
        navigation<ScreenRoute.Circle>(startDestination = ScreenRoute.Home) {
            circleScreen<ScreenRoute.Home>(navController) {
                HomeRoute(
                    onNavigateToActivity = { navController.navigate(ScreenRoute.Activity) },
                    onNavigateToEntry = { txId, isExpense ->
                        navController.navigate(ScreenRoute.Entry(txId = txId, isExpense = isExpense))
                    },
                    onNavigateToMembers = { navController.navigate(ScreenRoute.MembersRoster) },
                    onNavigateToSettings = { navController.navigate(ScreenRoute.Settings) },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            circleScreen<ScreenRoute.Activity>(navController) {
                ActivityRoute(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToEntry = { txId, isExpense ->
                        navController.navigate(ScreenRoute.Entry(txId = txId, isExpense = isExpense))
                    }
                )
            }

            circleScreen<ScreenRoute.Entry>(navController) {
                EntryRoute(
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            circleScreen<ScreenRoute.Settings>(navController) {
                SettingsRoute(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToYourCircles = {
                        CircleNavigation.returnToYourCircles(navController)
                    },
                    onNavigateToMyDetails = { navController.navigate(ScreenRoute.MyDetails) }
                )
            }

            circleScreen<ScreenRoute.MembersRoster>(navController) {
                MembersRosterRoute(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToMemberDetail = { memberDocId ->
                        navController.navigate(ScreenRoute.MemberDetail(memberDocId = memberDocId))
                    }
                )
            }

            circleScreen<ScreenRoute.MemberDetail>(navController) {
                MemberDetailRoute(
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToEntry = { txId, isExpense ->
                        navController.navigate(ScreenRoute.Entry(txId = txId, isExpense = isExpense))
                    },
                    onNavigateToMyDetails = { navController.navigate(ScreenRoute.MyDetails) }
                )
            }

            circleScreen<ScreenRoute.MyDetails>(navController) {
                MyDetailsRoute(
                    onNavigateBack = { navController.popBackStack() }
                )
            }
        }
    }
}
