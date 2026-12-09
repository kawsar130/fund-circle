package com.fundcircle.app.testutil

import androidx.lifecycle.SavedStateHandle
import androidx.navigation.testing.invoke
import com.fundcircle.app.presentation.navigation.ScreenRoute

/**
 * The SavedStateHandle a screen inside the circle graph gets at runtime: the circle's route
 * (`ScreenRoute.Circle(fundId)`), with the screen's own route on top when it has arguments
 * (Entry, MemberDetail). See `circleScreen` in presentation/navigation/CircleScope.kt.
 *
 * Needs Robolectric, as `SavedStateHandle(route = …)` does.
 */
fun circleHandle(fundId: String, route: ScreenRoute? = null): SavedStateHandle {
    val handles = listOfNotNull(SavedStateHandle(route = ScreenRoute.Circle(fundId)), route?.let { SavedStateHandle(route = it) })
    return SavedStateHandle(
        buildMap { handles.forEach { handle -> handle.keys().forEach { key -> put(key, handle.get<Any?>(key)) } } }
    )
}
