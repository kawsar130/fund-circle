package com.fundcircle.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fundcircle.app.core.theme.ThemePreferenceManager
import com.fundcircle.app.core.theme.isDark
import com.fundcircle.app.presentation.common.WriteRejectionUiAction
import com.fundcircle.app.presentation.common.WriteRejectionViewModel
import com.fundcircle.app.presentation.components.WriteRejectionNotice
import com.fundcircle.app.presentation.navigation.FundCircleNavHost
import com.fundcircle.app.presentation.theme.FundCircleTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var themePreferenceManager: ThemePreferenceManager

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val appearance by themePreferenceManager.appearance.collectAsStateWithLifecycle()
            FundCircleTheme(
                darkTheme = appearance.isDark(systemIsDark = isSystemInDarkTheme())
            ) {
                Box {
                    FundCircleNavHost()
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
}
