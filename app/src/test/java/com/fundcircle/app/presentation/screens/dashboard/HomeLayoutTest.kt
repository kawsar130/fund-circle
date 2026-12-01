package com.fundcircle.app.presentation.screens.dashboard

import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** The list's bottom padding clears the navigation bar and, when shown, the floating button. */
class HomeLayoutTest {

    @Test
    fun withFloatingButton_clearsNavigationBarButtonAndGap() {
        // 48dp 3-button bar + 24dp gap + 52dp button + 16dp breathing room
        assertThat(HomeLayout.listBottomPadding(navigationBar = 48.dp, showsFloatingButton = true)).isEqualTo(140.dp)
    }

    @Test
    fun withoutFloatingButton_stillClearsTheNavigationBar() {
        assertThat(HomeLayout.listBottomPadding(navigationBar = 48.dp, showsFloatingButton = false)).isEqualTo(72.dp)
    }

    @Test
    fun snackbarLift_clearsTheFloatingButton_onlyWhenItShows() {
        // 24dp gap + 52dp button + 8dp, so a snackbar sits just above the button.
        assertThat(HomeLayout.snackbarLift(showsFloatingButton = true)).isEqualTo(84.dp)
        assertThat(HomeLayout.snackbarLift(showsFloatingButton = false)).isEqualTo(0.dp)
    }
}
