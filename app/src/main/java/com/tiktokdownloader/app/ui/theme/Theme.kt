package com.tiktokdownloader.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/** Colores semanticos que consumen las pantallas, independientes de Material. */
@Immutable
data class AppColors(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val outline: Color,
    val primary: Color,
    val primaryAction: Color,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val onPrimaryAction: Color,
    val success: Color,
    val warning: Color,
    val error: Color
)

internal val DarkAppColors = AppColors(
    background = Ink,
    surface = SurfaceOne,
    surfaceElevated = SurfaceTwo,
    outline = Outline,
    primary = PrimaryViolet,
    primaryAction = PrimaryAction,
    accent = AccentCyan,
    textPrimary = TextPrimary,
    textSecondary = TextSecondary,
    onPrimaryAction = Color.White,
    success = SuccessGreen,
    warning = WarningAmber,
    error = ErrorRed
)

internal val AmoledAppColors = DarkAppColors.copy(
    background = InkAmoled,
    surface = SurfaceOneAmoled
)

internal val LightAppColors = AppColors(
    background = LightBackground,
    surface = LightSurface,
    surfaceElevated = LightSurfaceTwo,
    outline = LightOutline,
    primary = PrimaryViolet,
    primaryAction = PrimaryAction,
    accent = Color(Palette.LIGHT_ACCENT),
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    onPrimaryAction = Color.White,
    success = Color(0xFF15803D),
    warning = Color(0xFFB45309),
    error = Color(0xFFB91C1C)
)

val LocalAppColors = staticCompositionLocalOf { DarkAppColors }

private fun schemeFor(dark: Boolean, colors: AppColors) =
    if (dark) {
        darkColorScheme(
            primary = colors.primaryAction,
            onPrimary = colors.onPrimaryAction,
            primaryContainer = colors.primaryAction,
            onPrimaryContainer = colors.onPrimaryAction,
            secondary = colors.accent,
            onSecondary = colors.background,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceElevated,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.outline,
            error = colors.error,
            onError = colors.textPrimary
        )
    } else {
        lightColorScheme(
            primary = colors.primaryAction,
            onPrimary = colors.onPrimaryAction,
            primaryContainer = colors.surfaceElevated,
            onPrimaryContainer = colors.textPrimary,
            secondary = colors.accent,
            onSecondary = colors.background,
            background = colors.background,
            onBackground = colors.textPrimary,
            surface = colors.surface,
            onSurface = colors.textPrimary,
            surfaceVariant = colors.surfaceElevated,
            onSurfaceVariant = colors.textSecondary,
            outline = colors.outline,
            error = colors.error,
            onError = colors.textPrimary
        )
    }

internal fun appColorsFor(darkTheme: Boolean, amoled: Boolean): AppColors = when {
    !darkTheme -> LightAppColors
    amoled -> AmoledAppColors
    else -> DarkAppColors
}

@Composable
fun TikTokDownloaderTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    amoled: Boolean = false,
    content: @Composable () -> Unit
) {
    val colors = appColorsFor(darkTheme = darkTheme, amoled = amoled)
    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(darkTheme) {
            view.context.findActivity()?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }
    CompositionLocalProvider(
        LocalAppColors provides colors,
        LocalSpacing provides Spacing()
    ) {
        MaterialTheme(
            colorScheme = schemeFor(darkTheme, colors),
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
