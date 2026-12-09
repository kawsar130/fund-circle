package com.fundcircle.app

import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fundcircle.app.core.theme.ThemePreferenceManager
import com.fundcircle.app.core.theme.isDark
import com.fundcircle.app.presentation.common.WriteRejectionUiAction
import com.fundcircle.app.presentation.common.WriteRejectionViewModel
import com.fundcircle.app.presentation.components.WriteRejectionNotice
import com.fundcircle.app.presentation.navigation.AccountDeletedFlag
import com.fundcircle.app.presentation.navigation.FundCircleNavHost
import com.fundcircle.app.presentation.theme.DarkColorScheme
import com.fundcircle.app.presentation.theme.FundCircleTheme
import com.fundcircle.app.presentation.theme.LightColorScheme
import com.fundcircle.app.presentation.theme.applySystemBars
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var themePreferenceManager: ThemePreferenceManager

    /** True only on the fresh start after deleting the account, until the person leaves Sign in. */
    private var accountDeleted by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        accountDeleted = AccountDeletedFlag.consume(this, restored = savedInstanceState != null)
        applySavedAppearanceToWindow()

        setContent {
            val appearance by themePreferenceManager.appearance.collectAsStateWithLifecycle()
            FundCircleTheme(
                darkTheme = appearance.isDark(systemIsDark = isSystemInDarkTheme())
            ) {
                Box {
                    FundCircleNavHost(accountDeleted = accountDeleted, onAccountDeletedSeen = { accountDeleted = false })
                    // A change shown as saved that the server refused later, over any screen.
                    val rejections: WriteRejectionViewModel = hiltViewModel()
                    val rejectionState by rejections.uiState.collectAsStateWithLifecycle()
                    WriteRejectionNotice(
                        notice = rejectionState.current,
                        onDismiss = { rejections.onAction(WriteRejectionUiAction.Dismiss) }
                    )
                }
            }
        }
    }

    /**
     * Before the first frame, the window background and system bar icons follow the saved choice,
     * not the phone's own mode, so a forced Light or Dark doesn't flash the other one at start.
     */
    private fun applySavedAppearanceToWindow() {
        val systemIsDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val dark = themePreferenceManager.appearance.value.isDark(systemIsDark)
        val background = (if (dark) DarkColorScheme else LightColorScheme).background.toArgb()
        // The same bar styles FundCircleTheme applies on every later light/dark change.
        applySystemBars(dark)
        window.setBackgroundDrawable(ColorDrawable(background))
    }
}
