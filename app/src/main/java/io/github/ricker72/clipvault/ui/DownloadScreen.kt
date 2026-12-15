package io.github.ricker72.clipvault.ui

import android.app.DownloadManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.DOWNLOAD_NOT_FOUND
import io.github.ricker72.clipvault.data.DownloadFormat
import io.github.ricker72.clipvault.data.DownloadLabelSpec
import io.github.ricker72.clipvault.data.DownloadOutcome
import io.github.ricker72.clipvault.data.DownloadPhase
import io.github.ricker72.clipvault.data.DownloadPreview
import io.github.ricker72.clipvault.data.DownloadSnapshot
import io.github.ricker72.clipvault.data.DownloadSource
import io.github.ricker72.clipvault.data.HdDownloadRepository
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.aggregateOutcome
import io.github.ricker72.clipvault.data.mergeSnapshots
import io.github.ricker72.clipvault.data.toSnapshot
import io.github.ricker72.clipvault.ui.components.brandColor
import io.github.ricker72.clipvault.ui.components.preview.LoopingVideo
import io.github.ricker72.clipvault.ui.components.preview.previewAspectRatio
import android.util.Log
import io.github.ricker72.clipvault.ui.downloads.cancelDownload
import io.github.ricker72.clipvault.ui.downloads.openDownloadedFile
import io.github.ricker72.clipvault.ui.downloads.systemSnapshots
import io.github.ricker72.clipvault.ui.downloads.readableSize
import io.github.ricker72.clipvault.ui.theme.LocalAppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
internal fun DownloadScreen(
    platform: Platform,
    source: DownloadSource,
    label: String,
    preview: DownloadPreview,
    onBack: () -> Unit,
    labelSpec: DownloadLabelSpec = DownloadLabelSpec.Legacy(label)
) {
    val colors = LocalAppColors.current
    val accent = platform.brandColor
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var snapshots by remember(source) { mutableStateOf<List<DownloadSnapshot>>(emptyList()) }
    var outcome by remember(source) { mutableStateOf(DownloadOutcome.PENDING) }
    var cancelled by remember(source) { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    // El sondeo se detiene cuando la pantalla deja de estar visible.
    LaunchedEffect(source, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            when (source) {
                is DownloadSource.System -> {
                    val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                    while (true) {
                        val next = withContext(Dispatchers.IO) {
                            systemSnapshots(manager, listOf(source)).single()
                        }
                        snapshots = next
                        val nextOutcome = aggregateOutcome(next)
                        outcome = nextOutcome
                        if (nextOutcome != DownloadOutcome.PENDING) break
                        delay(500)
                    }
                }

                is DownloadSource.Hd -> {
                    // El servicio publica el primer estado desde otra corrutina.
                    val first = HdDownloadRepository.awaitState(source.jobId)
                    if (first != null) {
                        val snapshot = first.toSnapshot()
                        snapshots = listOf(snapshot)
                        outcome = aggregateOutcome(listOf(snapshot))
                    }
                    while (true) {
                        val hdState = HdDownloadRepository.state(source.jobId)
                        val snapshot = hdState?.toSnapshot()
                            ?: DownloadSnapshot(status = DOWNLOAD_NOT_FOUND)
                        snapshots = listOf(snapshot)
                        outcome = aggregateOutcome(listOf(snapshot))
                        if (outcome != DownloadOutcome.PENDING) break
                        delay(350)
                    }
                }

                is DownloadSource.Private -> {
                    Log.d("DownloadScreen", "Private download: itemId=${source.itemId}, filePath=${source.filePath}")
                    val snapshot = DownloadSnapshot(
                        status = DownloadManager.STATUS_SUCCESSFUL,
                        progress = 100,
                        fileName = source.filePath,
                        localUri = source.filePath
                    )
                    snapshots = listOf(snapshot)
                    outcome = DownloadOutcome.DONE
                    Log.d("DownloadScreen", "Private download snapshot: progress=100, outcome=DONE")
                }
            }
        }
    }

    val state = mergeSnapshots(snapshots)
    val status = state.status
    val progress = state.progress
    val bytes = state.bytes
    val total = state.total
    val fileName = state.fileName ?: localizedDownloadLabel(labelSpec, label)
    val localUri = state.localUri
    val displayLabel = localizedDownloadLabel(labelSpec, label)

    // Fondo estatico: la animacion infinita gastaba bateria sin aportar informacion.
    val background = remember(colors.background, colors.surface, accent) {
        Brush.linearGradient(
            colors = listOf(colors.background, colors.surface, accent.copy(alpha = 0.18f))
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.action_back),
                    tint = colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.downloads_screen_title),
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() }
            )
        }

        Spacer(modifier = Modifier.height(36.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = colors.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val stateColor = when {
                    cancelled || outcome == DownloadOutcome.FAILED ||
                        outcome == DownloadOutcome.NOT_FOUND -> colors.warning
                    outcome == DownloadOutcome.DONE -> colors.success
                    else -> accent
                }

                DownloadPreviewCard(preview = preview)

                Spacer(modifier = Modifier.height(18.dp))

                Text(
                    text = stringResource(statusLabel(outcome, status, cancelled, state.phase).res()),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = displayLabel,
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = fileName,
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                LinearProgressIndicator(
                    progress = { if (outcome == DownloadOutcome.DONE) 1f else progress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    color = stateColor,
                    trackColor = colors.outline
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(
                            R.string.percent_complete,
                            if (outcome == DownloadOutcome.DONE) 100 else progress
                        ),
                        color = stateColor,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = remember(context, total, bytes) {
                            readableSize(context, if (total > 0) total else bytes)
                        },
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    openDownloadedFile(context, source, localUri, fileName)
                },
                enabled = outcome == DownloadOutcome.DONE,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primaryAction,
                    contentColor = colors.onPrimaryAction,
                    disabledContainerColor = colors.surfaceElevated,
                    disabledContentColor = colors.textSecondary
                )
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_open), style = MaterialTheme.typography.labelLarge)
            }

            Spacer(modifier = Modifier.width(12.dp))

            OutlinedButton(
                onClick = {
                    cancelDownload(context, source)
                    cancelled = true
                    Toast.makeText(
                        context,
                        context.getString(R.string.toast_download_cancelled),
                        Toast.LENGTH_SHORT
                    ).show()
                    onBack()
                },
                enabled = outcome == DownloadOutcome.PENDING,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Icon(Icons.Rounded.Cancel, contentDescription = null, tint = colors.textPrimary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_cancel),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = onBack,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = MaterialTheme.shapes.medium
        ) {
            Text(
                text = stringResource(R.string.action_back),
                color = colors.textPrimary,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun DownloadPreviewCard(preview: DownloadPreview) {
    val colors = LocalAppColors.current
    var videoFailed by remember(preview.videoUrl) { mutableStateOf(false) }
    val videoUrl = preview.videoUrl?.takeIf { it.isNotBlank() }
    val showVideo = (preview.format == DownloadFormat.VIDEO || preview.format == DownloadFormat.AUDIO) &&
        videoUrl != null && !videoFailed
    val fallbackBackground = remember(colors.primary, colors.primaryAction, colors.accent) {
        Brush.linearGradient(listOf(colors.primary, colors.primaryAction, colors.accent))
    }
    val shadeBackground = remember {
        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f)))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(previewAspectRatio(preview.aspectRatio))
            .clip(MaterialTheme.shapes.medium)
            .background(colors.surfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        val imageUrl = preview.imageUrl
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = stringResource(R.string.downloads_cover_cd),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(fallbackBackground)
            )
        }

        if (showVideo) {
            LoopingVideo(
                videoUrl = videoUrl,
                modifier = Modifier.fillMaxSize(),
                onError = { videoFailed = true }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(shadeBackground)
        )

        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color.Black.copy(alpha = 0.62f))
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = localizedFormatBadge(preview.format),
                color = Color.White,
                style = MaterialTheme.typography.labelSmall
            )
        }

        if (showVideo) {
            Icon(
                imageVector = if (preview.format == DownloadFormat.AUDIO) {
                    Icons.Rounded.Audiotrack
                } else {
                    Icons.Rounded.PlayArrow
                },
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .size(22.dp)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
        ) {
            preview.author?.let {
                Text(
                    text = it,
                    color = colors.accent,
                    style = MaterialTheme.typography.labelSmall
                )
            }
            preview.title?.let {
                Text(
                    text = it,
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

internal enum class DownloadScreenStatus {
    CANCELLED,
    NOT_FOUND,
    FAILED,
    DONE,
    PAUSED,
    PROCESSING,
    PREPARING,
    DOWNLOADING
}

internal fun statusLabel(
    outcome: DownloadOutcome,
    status: Int,
    cancelled: Boolean,
    phase: DownloadPhase
): DownloadScreenStatus = when {
    cancelled -> DownloadScreenStatus.CANCELLED
    outcome == DownloadOutcome.NOT_FOUND -> DownloadScreenStatus.NOT_FOUND
    outcome == DownloadOutcome.FAILED -> DownloadScreenStatus.FAILED
    outcome == DownloadOutcome.DONE -> DownloadScreenStatus.DONE
    outcome == DownloadOutcome.PAUSED -> DownloadScreenStatus.PAUSED
    phase == DownloadPhase.POST_PROCESSING -> DownloadScreenStatus.PROCESSING
    status == DownloadManager.STATUS_PAUSED -> DownloadScreenStatus.PAUSED
    status == DownloadManager.STATUS_PENDING -> DownloadScreenStatus.PREPARING
    else -> DownloadScreenStatus.DOWNLOADING
}

@StringRes
internal fun DownloadScreenStatus.res(): Int = when (this) {
    DownloadScreenStatus.CANCELLED -> R.string.status_download_cancelled
    DownloadScreenStatus.NOT_FOUND -> R.string.status_download_not_found
    DownloadScreenStatus.FAILED -> R.string.status_download_error
    DownloadScreenStatus.DONE -> R.string.status_download_done
    DownloadScreenStatus.PAUSED -> R.string.status_download_paused
    DownloadScreenStatus.PROCESSING -> R.string.status_merging
    DownloadScreenStatus.PREPARING -> R.string.status_preparing
    DownloadScreenStatus.DOWNLOADING -> R.string.status_downloading
}
