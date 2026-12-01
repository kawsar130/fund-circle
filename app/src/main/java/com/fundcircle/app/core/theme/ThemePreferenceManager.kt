package com.fundcircle.app.core.theme

import android.content.SharedPreferences
import com.fundcircle.app.core.security.AppPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persists the chosen [AppearanceMode] independently from encrypted auth state.
 *
 * Storage keeps the key the earlier light/dark switch used, so existing choices survive: no saved
 * value means [AppearanceMode.SYSTEM], `true` means DARK and `false` means LIGHT.
 */
@Singleton
class ThemePreferenceManager @Inject constructor(
    @AppPreferences private val prefs: SharedPreferences,
    private val nightMode: AppNightMode
) {
    private val _appearance = MutableStateFlow(readPreference())
    val appearance: StateFlow<AppearanceMode> = _appearance.asStateFlow()

    /** Saves [mode] and notifies collectors at once. SYSTEM clears the saved choice. */
    fun setAppearance(mode: AppearanceMode) {
        prefs.edit().apply {
            when (mode) {
                AppearanceMode.SYSTEM -> remove(KEY_DARK_THEME_OVERRIDE)
                AppearanceMode.LIGHT -> putBoolean(KEY_DARK_THEME_OVERRIDE, false)
                AppearanceMode.DARK -> putBoolean(KEY_DARK_THEME_OVERRIDE, true)
            }
        }.apply()
        _appearance.value = mode
        nightMode.apply(mode)
    }

    /** Tells the system the saved choice; called when the app starts. */
    fun applySaved() {
        nightMode.apply(_appearance.value)
    }

    private fun readPreference(): AppearanceMode = when {
        !prefs.contains(KEY_DARK_THEME_OVERRIDE) -> AppearanceMode.SYSTEM
        prefs.getBoolean(KEY_DARK_THEME_OVERRIDE, false) -> AppearanceMode.DARK
        else -> AppearanceMode.LIGHT
    }

    companion object {
        const val KEY_DARK_THEME_OVERRIDE = "key_dark_theme_override"
    }
}
