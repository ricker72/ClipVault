package io.github.ricker72.clipvault.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.Public
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.ui.theme.BrandFacebook
import io.github.ricker72.clipvault.ui.theme.BrandTikTok
import io.github.ricker72.clipvault.ui.theme.BrandYouTube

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


