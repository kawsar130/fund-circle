package com.fundcircle.app.presentation.navigation

import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose routes.
 *
 * The open circle is a nested graph, [Circle], whose route holds the circle's `fundId` once.
 * The screens inside it (Home and below) carry only their own IDs; their ViewModels read the
 * circle with `toRoute<ScreenRoute.Circle>()` on their SavedStateHandle, because `circleScreen`
 * (CircleScope.kt) gives every screen in the graph the graph's arguments.
 */
@Serializable
sealed interface ScreenRoute {
    @Serializable data object Welcome : ScreenRoute
    @Serializable data object YourCircles : ScreenRoute
    @Serializable data object DeleteAccount : ScreenRoute
    @Serializable data object CreateCircle : ScreenRoute

    /** The open circle's graph. Its start destination is [Home]. */
    @Serializable data class Circle(val fundId: String) : ScreenRoute

    // Inside the Circle graph: no fundId here.
    @Serializable data object Home : ScreenRoute
    @Serializable data object Activity : ScreenRoute
    @Serializable data class Entry(val txId: String, val isExpense: Boolean) : ScreenRoute
    @Serializable data object MembersRoster : ScreenRoute
    @Serializable data class MemberDetail(val memberDocId: String) : ScreenRoute
    @Serializable data object MyDetails : ScreenRoute
    @Serializable data object Settings : ScreenRoute
}
