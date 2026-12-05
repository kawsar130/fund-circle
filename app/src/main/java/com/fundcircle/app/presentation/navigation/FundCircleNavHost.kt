package com.fundcircle.app.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.fundcircle.app.presentation.screens.account.DeleteAccountRoute
import com.fundcircle.app.presentation.screens.auth.AuthScreen
import com.fundcircle.app.presentation.screens.create.CreateCircleRoute
import com.fundcircle.app.presentation.screens.dashboard.DashboardRoute
import com.fundcircle.app.presentation.screens.detail.TransactionDetailRoute
import com.fundcircle.app.presentation.screens.hub.CircleHubRoute
import com.fundcircle.app.presentation.screens.ledger.TransactionsLedgerRoute
import com.fundcircle.app.presentation.screens.members.MembersRosterRoute
import com.fundcircle.app.presentation.screens.members.detail.MemberDetailRoute
import com.fundcircle.app.presentation.screens.profile.ProfileEditRoute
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
                onNavigateToHub = {
                    onAccountDeletedSeen()
                    navController.navigate(ScreenRoute.CircleHub) {
                        popUpTo(ScreenRoute.Welcome) { inclusive = true }
                    }
                },
                onNavigateToDashboard = { fundId ->
                    onAccountDeletedSeen()
                    CircleNavigation.openRememberedCircle(navController, fundId)
                }
            )
        }

        composable<ScreenRoute.CircleHub> {
            CircleHubRoute(
                onNavigateToDashboard = { fundId ->
                    CircleNavigation.openCircle(navController, fundId)
                },
                onNavigateToCreateCircle = {
                    navController.navigate(ScreenRoute.CreateCircle)
                },
                onNavigateToAuth = {
                    navController.navigate(ScreenRoute.Welcome) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onNavigateToDeleteAccount = { navController.navigate(ScreenRoute.DeleteAccount) }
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
                onNavigateToDashboard = { fundId ->
                    CircleNavigation.openCircle(navController, fundId) {
                        popUpTo(ScreenRoute.CircleHub) { inclusive = false }
                    }
                },
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable<ScreenRoute.Dashboard> {
            DashboardRoute(
                onNavigateToActivity = { fundId -> navController.navigate(ScreenRoute.TransactionsLedger(fundId = fundId)) },
                onNavigateToEntry = { fundId, txId, isExpense ->
                    navController.navigate(ScreenRoute.TransactionDetail(fundId = fundId, txId = txId, isExpense = isExpense))
                },
                onNavigateToMembers = { fundId -> navController.navigate(ScreenRoute.MembersRoster(fundId = fundId)) },
                onNavigateToSettings = { fundId -> navController.navigate(ScreenRoute.Settings(fundId = fundId)) },
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable<ScreenRoute.TransactionsLedger> {
            TransactionsLedgerRoute(
                onNavigateBack = { navController.popBackStack() },
                onNavigateToEntry = { fundId, txId, isExpense ->
                    navController.navigate(ScreenRoute.TransactionDetail(fundId = fundId, txId = txId, isExpense = isExpense))
                }
            )
        }

        composable<ScreenRoute.TransactionDetail> {
            TransactionDetailRoute(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        composable<ScreenRoute.Settings> { backStackEntry ->
            val settings = backStackEntry.toRoute<ScreenRoute.Settings>()
            SettingsRoute(
                fundId = settings.fundId,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToHub = {
                    CircleNavigation.returnToHub(navController)
                },
                onNavigateToProfile = { fundId ->
                    navController.navigate(ScreenRoute.ProfileEdit(fundId = fundId))
                }
            )
        }

        composable<ScreenRoute.MembersRoster> { backStackEntry ->
            val roster = backStackEntry.toRoute<ScreenRoute.MembersRoster>()
            MembersRosterRoute(
                fundId = roster.fundId,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToMemberDetail = { fundId, userId ->
                    navController.navigate(
                        ScreenRoute.MemberDetail(fundId = fundId, memberId = userId)
                    )
                }
            )
        }

        composable<ScreenRoute.MemberDetail> { backStackEntry ->
            val detail = backStackEntry.toRoute<ScreenRoute.MemberDetail>()
            MemberDetailRoute(
                fundId = detail.fundId,
                userId = detail.memberId,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigateToTransactionDetail = { fundId, txId, isExpense ->
                    navController.navigate(
                        ScreenRoute.TransactionDetail(fundId = fundId, txId = txId, isExpense = isExpense)
                    )
                },
                onNavigateToProfileEdit = { fundId ->
                    navController.navigate(
                        ScreenRoute.ProfileEdit(fundId = fundId)
                    )
                }
            )
        }

        composable<ScreenRoute.ProfileEdit> { backStackEntry ->
            val profile = backStackEntry.toRoute<ScreenRoute.ProfileEdit>()
            ProfileEditRoute(
                fundId = profile.fundId,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
