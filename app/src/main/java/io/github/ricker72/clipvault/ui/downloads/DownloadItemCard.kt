package io.github.ricker72.clipvault.ui.downloads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.DownloadFormat
import io.github.ricker72.clipvault.data.DownloadOutcome
import io.github.ricker72.clipvault.data.DownloadRecord
import io.github.ricker72.clipvault.ui.components.AppCard
import io.github.ricker72.clipvault.ui.components.StatusPill
import io.github.ricker72.clipvault.ui.components.brandColor
import io.github.ricker72.clipvault.ui.components.brandIcon
import io.github.ricker72.clipvault.ui.localizedDownloadLabel
import io.github.ricker72.clipvault.ui.localizedFormatBadge
import io.github.ricker72.clipvault.ui.theme.AppColors
import io.github.ricker72.clipvault.ui.theme.LocalAppColors

/** Tarjeta de una descarga: miniatura, metadatos, progreso y acciones. */
@Composable
internal fun DownloadItemCard(
    record: DownloadRecord,
    state: DownloadItemState,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit,
    onCompress: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val accent = record.platform.brandColor
    val snapshot = state.snapshot
    val active = !state.cancelled && isActiveOutcome(state.outcome)
    val done = !state.cancelled && state.outcome == DownloadOutcome.DONE
    val toneColor = statusTone(state.outcome, state.cancelled).color(colors)
    val title = record.preview.title?.takeIf { it.isNotBlank() }
        ?: context.localizedDownloadLabel(record.labelSpec, record.label)
    val sizeLabel = remember(context, snapshot.total, snapshot.bytes) {
        readableSize(context, if (snapshot.total > 0L) snapshot.total else snapshot.bytes)
    }

    AppCard(modifier = modifier.testTag("download_item")) {
        Row(verticalAlignment = Alignment.Top) {
            Thumbnail(record = record, accent = accent)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PlatformChip(record = record, accent = accent)
                    FormatChip(format = record.preview.format)
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = title,
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                record.preview.author?.takeIf { it.isNotBlank() }?.let { author ->
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = author,
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                StatusPill(
                    text = stringResource(downloadStatusLabel(state.outcome, snapshot.phase, state.cancelled).res()),
                    color = toneColor
                )
            }
        }

        if (active) {
            Spacer(modifier = Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { snapshot.progress.coerceIn(0, 100) / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = toneColor,
                trackColor = colors.outline
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(
                        R.string.percent_complete,
                        snapshot.progress.coerceIn(0, 100)
                    ),
                    color = toneColor,
                    style = MaterialTheme.typography.labelMedium
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = sizeLabel,
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
        ) {
            if (active) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("download_cancel"),
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cancel,
                        contentDescription = null,
                        tint = colors.textPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_cancel),
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (done) {
                Button(
                    onClick = onOpen,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("download_open"),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primaryAction,
                        contentColor = colors.onPrimaryAction
                    )
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_open),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (done && record.preview.format == DownloadFormat.VIDEO && onCompress != null) {
                OutlinedButton(
                    onClick = onCompress,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("download_compress"),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = stringResource(R.string.action_compress),
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (!active) {
                TextButton(
                    onClick = onRemove,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("download_remove")
                ) {
                    Text(
                        text = stringResource(R.string.action_remove),
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun Thumbnail(record: DownloadRecord, accent: Color) {
    val colors = LocalAppColors.current
    var failed by remember(record.preview.imageUrl) { mutableStateOf(false) }
    val image = record.preview.imageUrl
    val gradient = remember(accent, colors.primary) {
        Brush.linearGradient(
            listOf(accent.copy(alpha = 0.65f), colors.primary.copy(alpha = 0.45f))
        )
    }

    Box(
        modifier = Modifier
            .size(64.dp)
            .clip(MaterialTheme.shapes.small)
            .background(colors.surfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        if (image != null && !failed) {
            AsyncImage(
                model = image,
                contentDescription = stringResource(R.string.downloads_thumbnail_cd),
                contentScale = ContentScale.Crop,
                onError = { failed = true },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(gradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = formatIcon(record.preview.format),
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun PlatformChip(record: DownloadRecord, accent: Color) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accent.copy(alpha = 0.14f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = record.platform.brandIcon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = record.platform.displayName,
            color = colors.textPrimary,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun FormatChip(format: DownloadFormat) {
    val colors = LocalAppColors.current
    Text(
        text = localizedFormatBadge(format),
        color = colors.textSecondary,
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(colors.surfaceElevated)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

private fun DownloadStatusTone.color(colors: AppColors): Color = when (this) {
    DownloadStatusTone.SUCCESS -> colors.success
    DownloadStatusTone.ERROR -> colors.error
    DownloadStatusTone.WARNING -> colors.warning
    DownloadStatusTone.ACCENT -> colors.accent
}

private fun formatIcon(format: DownloadFormat): ImageVector = when (format) {
    DownloadFormat.VIDEO -> Icons.Rounded.PlayCircleFilled
    DownloadFormat.IMAGE -> Icons.Rounded.Image
    DownloadFormat.AUDIO -> Icons.Rounded.Audiotrack
}
