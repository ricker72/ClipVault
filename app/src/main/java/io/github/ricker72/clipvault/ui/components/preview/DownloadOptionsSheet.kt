package io.github.ricker72.clipvault.ui.components.preview

import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.FilterChip
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.DownloadMedia
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.VideoQuality
import io.github.ricker72.clipvault.data.storage.SaveDestination
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import io.github.ricker72.clipvault.ui.IconPack
import io.github.ricker72.clipvault.ui.components.SectionHeader
import io.github.ricker72.clipvault.ui.components.StatusPill
import io.github.ricker72.clipvault.ui.components.brandColor
import io.github.ricker72.clipvault.ui.theme.LocalAppColors

/**
 * Hoja de descargas: reune todas las calidades, el audio y las imagenes en un
 * unico lugar. Cada fila conserva el flujo de encolado existente.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DownloadOptionsSheet(
    media: DownloadMedia,
    platform: Platform,
    onDismiss: () -> Unit,
    onDownloadVideo: (VideoQuality, SaveDestination) -> Unit,
    onDownloadAudio: (SaveDestination) -> Unit,
    onDownloadImages: (List<String>, SaveDestination) -> Unit
) {
    val colors = LocalAppColors.current
    val accent = platform.brandColor
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var destination by rememberSaveable { mutableStateOf(SaveDestination.PRIVATE_VAULT) }
    val imageUrls = media.imageUrls
    var selectedImageIndexes by remember(imageUrls) {
        mutableStateOf(imageUrls.indices.toSet())
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        contentColor = colors.textPrimary,
        modifier = Modifier.testTag("download_options_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(
                text = stringResource(R.string.options_title),
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleLarge
            )
            Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 12.dp)) {
                FilterChip(
                    selected = destination == SaveDestination.DOWNLOADS_EXPORT,
                    onClick = { destination = SaveDestination.DOWNLOADS_EXPORT },
                    label = { Text("Downloads") }
                )
                FilterChip(
                    selected = destination == SaveDestination.PRIVATE_VAULT,
                    onClick = { destination = SaveDestination.PRIVATE_VAULT },
                    label = { Text("Vault") }
                )
            }
            Text(
                text = stringResource(R.string.options_subtitle, platform.displayName),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 2.dp)
            )

            val qualities = media.videoQualities.ifEmpty {
                listOfNotNull(
                    media.videoUrl?.let {
                        VideoQuality(label = "Video", height = 0, videoUrl = it)
                    }
                )
            }

            if (qualities.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))
                SectionHeader(
                    title = stringResource(R.string.options_video_section),
                    subtitle = stringResource(R.string.options_video_section_description)
                )
                Spacer(modifier = Modifier.height(8.dp))
                qualities.forEach { quality ->
                    DownloadOptionRow(
                        icon = painterResource(id = IconPack.download),
                        title = stringResource(R.string.options_video_row, quality.label),
                        subtitle = qualityDetail(quality, context),
                        badge = qualityBadge(quality),
                        accent = accent,
                        onClick = {
                            onDismiss()
                            onDownloadVideo(quality, destination)
                        },
                        modifier = Modifier.testTag("quality_row_${quality.label}")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            if (imageUrls.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                SectionHeader(
                    title = stringResource(R.string.options_images_section),
                    subtitle = pluralStringResource(
                        R.plurals.download_label_images,
                        imageUrls.size,
                        imageUrls.size
                    )
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (platform == Platform.TIKTOK) {
                    SlideshowImageSelector(
                        imageUrls = imageUrls,
                        selectedIndexes = selectedImageIndexes,
                        onSelectionChanged = { selectedImageIndexes = it },
                        modifier = Modifier.testTag("slideshow_selector")
                    )
                    Button(
                        onClick = {
                            val selectedUrls = imageUrls.filterIndexed { index, _ ->
                                index in selectedImageIndexes
                            }
                            onDismiss()
                            onDownloadImages(selectedUrls, destination)
                        },
                        enabled = selectedImageIndexes.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("option_download_selected_images")
                    ) {
                        Text(
                            text = stringResource(
                                R.string.slideshow_download_selected,
                                selectedImageIndexes.size
                            )
                        )
                    }
                } else {
                    DownloadOptionRow(
                        icon = null,
                        title = stringResource(R.string.options_download_images),
                        subtitle = stringResource(
                            R.string.options_images_section_description,
                            imageUrls.size
                        ),
                        badge = null,
                        accent = colors.accent,
                        onClick = {
                            onDismiss()
                            onDownloadImages(imageUrls, destination)
                        },
                        modifier = Modifier.testTag("option_images")
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (media.hasAudio) {
                Spacer(modifier = Modifier.height(6.dp))
                val audioLabel = audioFormatLabel(platform, media.audioExtension)
                SectionHeader(
                    title = stringResource(R.string.options_audio_section),
                    subtitle = stringResource(R.string.options_audio_section_description)
                )
                Spacer(modifier = Modifier.height(8.dp))
                DownloadOptionRow(
                    icon = null,
                    title = stringResource(R.string.options_audio_row, audioLabel),
                    subtitle = stringResource(R.string.options_audio_description, audioLabel),
                    badge = null,
                    accent = colors.primary,
                    onClick = {
                        onDismiss()
                        onDownloadAudio(destination)
                    },
                    modifier = Modifier.testTag("option_audio")
                )
            }
        }
    }
}

@Composable
internal fun DownloadOptionRow(
    icon: Painter?,
    title: String,
    subtitle: String,
    badge: String?,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(colors.surfaceElevated)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.textPrimary,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (badge != null) {
            StatusPill(text = badge, color = accent)
            Spacer(modifier = Modifier.width(8.dp))
        }
    }
}

private fun qualityDetail(quality: VideoQuality, context: Context): String {
    val size = if (quality.sizeBytes > 0L) {
        Formatter.formatShortFileSize(context, quality.sizeBytes)
    } else {
        context.getString(R.string.options_size_variable)
    }
    return if (quality.requiresMux) "$size · ${context.getString(R.string.options_size_hd_audio)}" else "$size · ${context.getString(R.string.options_size_ready)}"
}
