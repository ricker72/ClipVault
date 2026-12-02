package io.github.ricker72.clipvault.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Paleta unica de la app. Los valores se exponen como `Long` ARGB para poder
 * verificar el contraste WCAG en pruebas JVM sin depender de Android.
 */
internal object Palette {
    // Premium dark
    const val INK = 0xFF090B12
    const val INK_AMOLED = 0xFF000000
    const val SURFACE_1 = 0xFF151925
    const val SURFACE_1_AMOLED = 0xFF0C0E14
    const val SURFACE_2 = 0xFF1D2232
    const val OUTLINE = 0xFF2A3143
    const val TEXT_PRIMARY = 0xFFF4F6FB
    const val TEXT_SECONDARY = 0xFFA7AFC2

    // Identidad
    const val PRIMARY = 0xFF8257FF
    const val PRIMARY_ACTION = 0xFF6B3BE8
    const val ACCENT = 0xFF35D6E8

    // Estados
    const val SUCCESS = 0xFF4ADE80
    const val WARNING = 0xFFFBBF24
    const val ERROR = 0xFFF87171

    // Light
    const val LIGHT_BACKGROUND = 0xFFF6F7FB
    const val LIGHT_SURFACE = 0xFFFFFFFF
    const val LIGHT_SURFACE_2 = 0xFFEDEFF6
    const val LIGHT_OUTLINE = 0xFFD5DAE6
    const val LIGHT_TEXT = 0xFF0B0D14
    const val LIGHT_TEXT_SECONDARY = 0xFF4B5568
    const val LIGHT_ACCENT = 0xFF0A7280

    // Marcas: identificadores secundarios, no protagonistas de la app
    const val BRAND_TIKTOK = 0xFFFE2C55
    const val BRAND_YOUTUBE = 0xFFFF0033
    const val BRAND_FACEBOOK = 0xFF1877F2
}

val Ink = Color(Palette.INK)
val InkAmoled = Color(Palette.INK_AMOLED)
val SurfaceOne = Color(Palette.SURFACE_1)
val SurfaceOneAmoled = Color(Palette.SURFACE_1_AMOLED)
val SurfaceTwo = Color(Palette.SURFACE_2)
val Outline = Color(Palette.OUTLINE)
val TextPrimary = Color(Palette.TEXT_PRIMARY)
val TextSecondary = Color(Palette.TEXT_SECONDARY)

val PrimaryViolet = Color(Palette.PRIMARY)
val PrimaryAction = Color(Palette.PRIMARY_ACTION)
val AccentCyan = Color(Palette.ACCENT)

val SuccessGreen = Color(Palette.SUCCESS)
val WarningAmber = Color(Palette.WARNING)
val ErrorRed = Color(Palette.ERROR)

val LightBackground = Color(Palette.LIGHT_BACKGROUND)
val LightSurface = Color(Palette.LIGHT_SURFACE)
val LightSurfaceTwo = Color(Palette.LIGHT_SURFACE_2)
val LightOutline = Color(Palette.LIGHT_OUTLINE)
val LightTextPrimary = Color(Palette.LIGHT_TEXT)
val LightTextSecondary = Color(Palette.LIGHT_TEXT_SECONDARY)

val BrandTikTok = Color(Palette.BRAND_TIKTOK)
val BrandYouTube = Color(Palette.BRAND_YOUTUBE)
val BrandFacebook = Color(Palette.BRAND_FACEBOOK)
