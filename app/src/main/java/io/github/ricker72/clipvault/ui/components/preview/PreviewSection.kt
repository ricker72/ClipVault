package io.github.ricker72.clipvault.ui.components.preview

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.DownloadMedia
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.VideoQuality
import io.github.ricker72.clipvault.data.storage.SaveDestination
import io.github.ricker72.clipvault.ui.IconPack
import io.github.ricker72.clipvault.ui.components.PrimaryActionButton
import io.github.ricker72.clipvault.ui.components.StatusPill
import io.github.ricker72.clipvault.ui.components.brandColor
import io.github.ricker72.clipvault.ui.theme.LocalAppColors

/**
 * Vista previa completa de un resultado: medios, metadatos, formatos y acceso
 * a la hoja de descargas y al reproductor. No conoce el motor de descargas.
 */
@Composable
internal fun PreviewSection(
    media: DownloadMedia,
    platform: Platform,
    onDownloadVideo: (VideoQuality, SaveDestination) -> Unit,
    onDownloadAudio: (SaveDestination) -> Unit,
    onDownloadImages: (List<String>, SaveDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val accent = platform.brandColor
    var showPlayer by rememberSaveable { mutableStateOf(false) }
    var showOptions by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(media) {
        showPlayer = false
        showOptions = false
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("preview_section")
    ) {
        val isCarousel = media.imageUrls.size > 1 && !media.hasVideo
        if (isCarousel) {
            PreviewGallery(imageUrls = media.imageUrls, accent = accent)
        } else {
            PreviewHero(
                media = media,
                platform = platform,
                onPlay = { showPlayer = true }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = media.title?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.preview_default_title, platform.displayName),
            color = colors.textPrimary,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        media.author?.takeIf { it.isNotBlank() }?.let { author ->
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = author,
                color = colors.accent,
                style = MaterialTheme.typography.labelLarge
            )
        }

        val facts = buildList {
            bestQualityLabel(media)?.let { label ->
                add(
                    Fact(
                        icon = painterResource(id = IconPack.videoHd),
                        text = if (label == "Video") {
                            stringResource(R.string.preview_video)
                        } else {
                            stringResource(R.string.preview_up_to_quality, label)
                        },
                        tag = "preview_fact_video"
                    )
                )
            }
            if (media.hasAudio) {
                add(
                    Fact(
                        icon = null,
                        text = audioFormatLabel(platform, media.audioExtension),
                        tag = "preview_fact_audio"
                    )
                )
            }
            if (media.hasImages) {
                val count = media.imageUrls.size
                add(
                    Fact(
                        icon = null,
                        text = pluralStringResource(R.plurals.image_count, count, count),
                        tag = "preview_fact_images"
                    )
                )
            }
        }

        if (facts.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(count = facts.size, key = { facts[it].tag }) { index ->
                    val fact = facts[index]
                    StatusPill(
                        text = fact.text,
                        color = colors.accent,
                        icon = fact.icon,
                        modifier = Modifier.testTag(fact.tag)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (media.hasPreview || media.hasVideo) {
                OutlinedButton(
                    onClick = { showPlayer = true },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 54.dp)
                        .testTag("preview_play_cta"),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Image(
                        painter = painterResource(id = IconPack.videoHd),
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.preview_play),
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            PrimaryActionButton(
                text = stringResource(R.string.preview_download),
                onClick = { showOptions = true },
                icon = painterResource(id = IconPack.download),
                enabled = media.hasVideo || media.hasAudio || media.hasImages,
                modifier = Modifier
                    .weight(1f)
                    .testTag("preview_download_cta")
            )
        }
    }

    if (showOptions) {
        DownloadOptionsSheet(
            media = media,
            platform = platform,
            onDismiss = { showOptions = false },
            onDownloadVideo = onDownloadVideo,
            onDownloadAudio = onDownloadAudio,
            onDownloadImages = onDownloadImages
        )
    }

    if (showPlayer) {
        val playUrl = media.previewUrl ?: media.videoUrl
        playUrl?.let { url ->
            PreviewPlayerDialog(
                videoUrl = url,
                title = media.title,
                aspectRatio = media.aspectRatio,
                onDismiss = { showPlayer = false }
            )
        }
    }
}

private data class Fact(
    val icon: Painter?,
    val text: String,
    val tag: String
)
