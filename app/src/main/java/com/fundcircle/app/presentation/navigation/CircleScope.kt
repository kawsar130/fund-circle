package com.fundcircle.app.presentation.navigation

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable

/**
 * A screen inside the [ScreenRoute.Circle] graph.
 *
 * Navigation gives a destination only its own route's arguments, so a screen opened inside the
 * graph (Activity, Members, Settings, …) would not see the graph's `fundId`. This puts the
 * graph's arguments under the screen's own in the defaults of every ViewModel the screen creates,
 * so each ViewModel reads the circle the one way it reads any route:
 * `toRoute<ScreenRoute.Circle>()` on its SavedStateHandle, next to its own
 * `toRoute<ScreenRoute.X>()`. ViewModels never see the NavController.
 *
 * Only screens inside `navigation<ScreenRoute.Circle>` may use this.
 */
internal inline fun <reified T : ScreenRoute> NavGraphBuilder.circleScreen(
    navController: NavController,
    noinline content: @Composable (NavBackStackEntry) -> Unit
) {
    composable<T> { entry ->
        CircleScope(navController, entry) { content(entry) }
    }
}

@Composable
internal fun CircleScope(
    navController: NavController,
    entry: NavBackStackEntry,
    content: @Composable () -> Unit
) {
    // Keyed on the entry and read once: during the exit animation after the circle is left,
    // the Circle entry is already off the back stack, and looking it up again would throw.
    val owner = remember(entry) {
        val circle = navController.getBackStackEntry<ScreenRoute.Circle>()
        CircleScreenViewModelOwner(entry, circleArguments(circle.arguments, entry.arguments))
    }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner, content = content)
}

/** The circle graph's arguments, then the screen's own on top (a screen's own wins a name clash). */
internal fun circleArguments(circleArguments: Bundle?, screenArguments: Bundle?): Bundle =
    Bundle().apply {
        circleArguments?.let(::putAll)
        screenArguments?.let(::putAll)
    }

/**
 * The screen's own back-stack entry (same store, same saved state, same factory, which
 * `hiltViewModel()` wraps with Hilt's), with [arguments] as the ViewModels' default arguments.
 */
internal class CircleScreenViewModelOwner(
    private val entry: NavBackStackEntry,
    private val arguments: Bundle
) : ViewModelStoreOwner by entry, HasDefaultViewModelProviderFactory {

    override val defaultViewModelProviderFactory: ViewModelProvider.Factory
        get() = entry.defaultViewModelProviderFactory

    override val defaultViewModelCreationExtras: CreationExtras
        get() = MutableCreationExtras(entry.defaultViewModelCreationExtras).apply {
            set(DEFAULT_ARGS_KEY, Bundle(arguments))
        }
}
