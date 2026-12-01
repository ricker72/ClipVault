package com.tiktokdownloader.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.Public
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.tiktokdownloader.app.data.Platform
import com.tiktokdownloader.app.ui.theme.BrandFacebook
import com.tiktokdownloader.app.ui.theme.BrandTikTok
import com.tiktokdownloader.app.ui.theme.BrandYouTube

/** Identidad secundaria: la marca solo colorea el acento de cada plataforma. */
internal val Platform.brandColor: Color
    get() = when (this) {
        Platform.TIKTOK -> BrandTikTok
        Platform.YOUTUBE -> BrandYouTube
        Platform.FACEBOOK -> BrandFacebook
    }

internal val Platform.brandIcon: ImageVector
    get() = when (this) {
        Platform.TIKTOK -> Icons.Rounded.MusicNote
        Platform.YOUTUBE -> Icons.Rounded.PlayCircleFilled
        Platform.FACEBOOK -> Icons.Rounded.Public
    }

internal val Platform.tagline: String
    get() = when (this) {
        Platform.TIKTOK -> "Videos · Imágenes · MP3"
        Platform.YOUTUBE -> "Videos · MP4 · MP3"
        Platform.FACEBOOK -> "Videos · HD · MP4"
    }

internal val Platform.headline: String
    get() = when (this) {
        Platform.TIKTOK -> "Descarga sin marca de agua"
        Platform.YOUTUBE -> "Descarga videos y MP3 de YouTube"
        Platform.FACEBOOK -> "Descarga videos de Facebook"
    }
