package com.tiktokdownloader.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val DarkColorScheme = darkColorScheme(
    primary = TikTokPink,
    secondary = TikTokCyan,
    tertiary = TikTokPurple,
    background = TikTokBlack,
    surface = TikTokDark,
    onPrimary = TikTokWhite,
    onSecondary = TikTokBlack,
    onBackground = TikTokWhite,
    onSurface = TikTokWhite,
    surfaceVariant = TikTokGray
)

@Composable
fun TikTokDownloaderTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}
