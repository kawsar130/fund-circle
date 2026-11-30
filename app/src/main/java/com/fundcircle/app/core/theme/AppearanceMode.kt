package com.fundcircle.app.core.theme

/** How the app picks light or dark: follow the phone (the default), or always one of them. */
enum class AppearanceMode { SYSTEM, LIGHT, DARK }

/** Whether this mode shows dark colours, given the phone's own setting. */
fun AppearanceMode.isDark(systemIsDark: Boolean): Boolean = when (this) {
    AppearanceMode.SYSTEM -> systemIsDark
    AppearanceMode.LIGHT -> false
    AppearanceMode.DARK -> true
}
