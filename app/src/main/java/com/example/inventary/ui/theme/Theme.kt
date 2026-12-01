package com.example.inventary.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = IndigoPrimaryLight,
    onPrimary = IndigoOnPrimaryLight,
    primaryContainer = IndigoPrimaryContainerLight,
    onPrimaryContainer = IndigoOnPrimaryContainerLight,
    secondary = TealSecondaryLight,
    onSecondary = TealOnSecondaryLight,
    secondaryContainer = TealSecondaryContainerLight,
    onSecondaryContainer = TealOnSecondaryContainerLight,
    tertiary = AmberTertiaryLight,
    onTertiary = AmberOnTertiaryLight,
    tertiaryContainer = AmberTertiaryContainerLight,
    onTertiaryContainer = AmberOnTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight
)

private val DarkColorScheme = darkColorScheme(
    primary = IndigoPrimaryDark,
    onPrimary = IndigoOnPrimaryDark,
    primaryContainer = IndigoPrimaryContainerDark,
    onPrimaryContainer = IndigoOnPrimaryContainerDark,
    secondary = TealSecondaryDark,
    onSecondary = TealOnSecondaryDark,
    secondaryContainer = TealSecondaryContainerDark,
    onSecondaryContainer = TealOnSecondaryContainerDark,
    tertiary = AmberTertiaryDark,
    onTertiary = AmberOnTertiaryDark,
    tertiaryContainer = AmberTertiaryContainerDark,
    onTertiaryContainer = AmberOnTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark
)

@Composable
fun InventaryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Desactivamos dynamicColor por defecto para mantener la identidad visual corporativa
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val targetColorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val colorScheme = animateColorScheme(targetColorScheme)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

@Composable
private fun animatedThemeColor(targetValue: Color): Color {
    return animateColorAsState(
        targetValue = targetValue,
        animationSpec = tween(durationMillis = 320),
        label = "ThemeColorTransition"
    ).value
}

@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    return target.copy(
        primary = animatedThemeColor(target.primary),
        onPrimary = animatedThemeColor(target.onPrimary),
        primaryContainer = animatedThemeColor(target.primaryContainer),
        onPrimaryContainer = animatedThemeColor(target.onPrimaryContainer),
        secondary = animatedThemeColor(target.secondary),
        onSecondary = animatedThemeColor(target.onSecondary),
        secondaryContainer = animatedThemeColor(target.secondaryContainer),
        onSecondaryContainer = animatedThemeColor(target.onSecondaryContainer),
        tertiary = animatedThemeColor(target.tertiary),
        onTertiary = animatedThemeColor(target.onTertiary),
        tertiaryContainer = animatedThemeColor(target.tertiaryContainer),
        onTertiaryContainer = animatedThemeColor(target.onTertiaryContainer),
        background = animatedThemeColor(target.background),
        onBackground = animatedThemeColor(target.onBackground),
        surface = animatedThemeColor(target.surface),
        onSurface = animatedThemeColor(target.onSurface),
        surfaceVariant = animatedThemeColor(target.surfaceVariant),
        onSurfaceVariant = animatedThemeColor(target.onSurfaceVariant),
        surfaceContainer = animatedThemeColor(target.surfaceContainer),
        surfaceContainerLow = animatedThemeColor(target.surfaceContainerLow),
        surfaceContainerHigh = animatedThemeColor(target.surfaceContainerHigh),
        surfaceContainerLowest = animatedThemeColor(target.surfaceContainerLowest),
        surfaceContainerHighest = animatedThemeColor(target.surfaceContainerHighest),
        outline = animatedThemeColor(target.outline),
        outlineVariant = animatedThemeColor(target.outlineVariant),
        error = animatedThemeColor(target.error),
        onError = animatedThemeColor(target.onError),
        errorContainer = animatedThemeColor(target.errorContainer),
        onErrorContainer = animatedThemeColor(target.onErrorContainer)
    )
}