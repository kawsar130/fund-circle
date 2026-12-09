package com.fundcircle.app.presentation.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView

// Direction C: neutral ground and panels, ink for actions. Every Material role is mapped so screens
// built on stock Material components stay readable (docs/Design_Tokens.md, "Material 3 mapping").
val LightColorScheme = lightColorScheme(
    primary = InkLight,
    onPrimary = PanelLight,
    primaryContainer = GroundLight,
    onPrimaryContainer = InkLight,
    inversePrimary = PanelLight,
    secondary = Ink2Light,
    onSecondary = PanelLight,
    secondaryContainer = GroundLight,
    onSecondaryContainer = InkLight,
    tertiary = Ink2Light,
    onTertiary = PanelLight,
    tertiaryContainer = GroundLight,
    onTertiaryContainer = InkLight,
    error = DangerLight,
    onError = PanelLight,
    errorContainer = GroundLight,
    onErrorContainer = DangerLight,
    background = GroundLight,
    onBackground = InkLight,
    surface = PanelLight,
    onSurface = InkLight,
    surfaceVariant = GroundLight,
    onSurfaceVariant = Ink2Light,
    surfaceTint = PanelLight,
    inverseSurface = InkLight,
    inverseOnSurface = PanelLight,
    outline = Ink3Light,
    outlineVariant = LineLight,
    surfaceBright = PanelLight,
    surfaceDim = GroundLight,
    surfaceContainerLowest = PanelLight,
    surfaceContainerLow = PanelLight,
    surfaceContainer = PanelLight,
    surfaceContainerHigh = PanelLight,
    surfaceContainerHighest = PanelLight
)

val DarkColorScheme = darkColorScheme(
    primary = InkDark,
    onPrimary = PanelDark,
    primaryContainer = GroundDark,
    onPrimaryContainer = InkDark,
    inversePrimary = PanelDark,
    secondary = Ink2Dark,
    onSecondary = PanelDark,
    secondaryContainer = GroundDark,
    onSecondaryContainer = InkDark,
    tertiary = Ink2Dark,
    onTertiary = PanelDark,
    tertiaryContainer = GroundDark,
    onTertiaryContainer = InkDark,
    error = DangerDark,
    onError = GroundDark,
    errorContainer = GroundDark,
    onErrorContainer = DangerDark,
    background = GroundDark,
    onBackground = InkDark,
    surface = PanelDark,
    onSurface = InkDark,
    surfaceVariant = GroundDark,
    onSurfaceVariant = Ink2Dark,
    surfaceTint = PanelDark,
    inverseSurface = InkDark,
    inverseOnSurface = PanelDark,
    outline = Ink3Dark,
    outlineVariant = LineDark,
    surfaceBright = PanelDark,
    surfaceDim = GroundDark,
    surfaceContainerLowest = PanelDark,
    surfaceContainerLow = PanelDark,
    surfaceContainer = PanelDark,
    surfaceContainerHigh = PanelDark,
    surfaceContainerHighest = PanelDark
)

/** Colours that are not Material roles. Read them through [FundCircleTheme.colors]. */
@Immutable
data class FundCircleColors(
    /** Amounts coming in, and nothing else. */
    val moneyIn: Color,
    /** Fill behind other people's initials. */
    val avatar: Color
)

val LightFundCircleColors = FundCircleColors(moneyIn = MoneyInLight, avatar = AvatarLight)
val DarkFundCircleColors = FundCircleColors(moneyIn = MoneyInDark, avatar = AvatarDark)

val LocalFundCircleColors = staticCompositionLocalOf { LightFundCircleColors }

/** Theme values beyond [MaterialTheme], for the active light or dark mode. */
object FundCircleTheme {
    val colors: FundCircleColors
        @Composable
        @ReadOnlyComposable
        get() = LocalFundCircleColors.current
}

/** Exposes the active Fund Circle dark/light theme flag to screens that read resolved dark-mode styling. */
val LocalFundCircleDarkTheme = staticCompositionLocalOf { false }

/**
 * Android's own navigation bar scrims (90% white, 50% near-black), used below Android 10, where the
 * bar has no contrast handling of its own, so rows don't show through the 3-button bar.
 */
const val LightNavigationScrim: Int = 0xE6FFFFFF.toInt()
const val DarkNavigationScrim: Int = 0x801B1B1B.toInt()

/** The navigation bar colour to set for [dark] on Android [sdkInt]; null where the system handles it. */
fun navigationBarScrim(dark: Boolean, sdkInt: Int): Int? =
    if (sdkInt < Build.VERSION_CODES.Q) (if (dark) DarkNavigationScrim else LightNavigationScrim) else null

/** The status and navigation bar styles that [enableEdgeToEdge] applies. */
class SystemBarStyles(val statusBar: SystemBarStyle, val navigationBar: SystemBarStyle)

/**
 * Transparent bars whose icons follow [dark]. Below Android 10 the navigation bar keeps Android's own
 * scrim ([navigationBarScrim]), so rows don't show through the 3-button bar. From Android 10 the
 * system handles contrast, and a scrim there would draw a band behind the bar.
 */
fun systemBarStyles(dark: Boolean, sdkInt: Int): SystemBarStyles {
    val transparent = android.graphics.Color.TRANSPARENT
    val bars = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
    val navigationBar = when {
        navigationBarScrim(dark, sdkInt) == null -> bars
        dark -> SystemBarStyle.dark(DarkNavigationScrim)
        else -> SystemBarStyle.light(LightNavigationScrim, DarkNavigationScrim)
    }
    return SystemBarStyles(statusBar = bars, navigationBar = navigationBar)
}

/**
 * Draws this activity edge to edge with [systemBarStyles] for [dark]. enableEdgeToEdge sets the bar
 * icons, the scrim below Android 10 and the contrast handling together, so no deprecated window
 * colour is set here. Safe to call again whenever the theme changes.
 */
fun ComponentActivity.applySystemBars(dark: Boolean) {
    val styles = systemBarStyles(dark, Build.VERSION.SDK_INT)
    enableEdgeToEdge(statusBarStyle = styles.statusBar, navigationBarStyle = styles.navigationBar)
}

@Composable
fun FundCircleTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Invariant 7: dynamic wallpaper colour stays off so money-in green and danger red keep their meaning.
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current

    if (!view.isInEditMode) {
        val activity = view.context.findActivity()
        // The activity no longer restarts on a light/dark change (configChanges="uiMode"), so the
        // bars follow the theme here. This runs only when the theme changes, not on every composition.
        if (activity is ComponentActivity) {
            DisposableEffect(activity, darkTheme) {
                activity.applySystemBars(darkTheme)
                onDispose {}
            }
        }
        SideEffect {
            val window = activity?.window ?: return@SideEffect
            // The window behind Compose follows the theme too. Only on a real change: setting a new
            // drawable on every composition re-lays out the window.
            val background = colorScheme.background.toArgb()
            if ((window.decorView.background as? ColorDrawable)?.color != background) {
                window.setBackgroundDrawable(ColorDrawable(background))
            }
        }
    }

    CompositionLocalProvider(
        LocalFundCircleDarkTheme provides darkTheme,
        LocalFundCircleColors provides if (darkTheme) DarkFundCircleColors else LightFundCircleColors
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = Shapes,
            content = content
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
