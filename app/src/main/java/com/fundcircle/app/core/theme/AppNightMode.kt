package com.fundcircle.app.core.theme

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tells the system which mode the app uses, so the splash screen and window background follow the
 * saved choice before Compose draws anything (no flash of the phone's own mode at start).
 */
interface AppNightMode {
    fun apply(mode: AppearanceMode)
}

/**
 * Android 12+ remembers the app's mode itself ([UiModeManager.setApplicationNightMode]). Earlier
 * versions have no such setting; MainActivity sets the window colours before the first frame there.
 */
@Singleton
class SystemAppNightMode @Inject constructor(
    @ApplicationContext private val context: Context
) : AppNightMode {
    override fun apply(mode: AppearanceMode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val uiModeManager = context.getSystemService(UiModeManager::class.java) ?: return
        uiModeManager.setApplicationNightMode(
            when (mode) {
                AppearanceMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                AppearanceMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                AppearanceMode.DARK -> UiModeManager.MODE_NIGHT_YES
            }
        )
    }
}

@Module
@InstallIn(SingletonComponent::class)
abstract class AppNightModeModule {
    @Binds
    abstract fun bindAppNightMode(impl: SystemAppNightMode): AppNightMode
}
