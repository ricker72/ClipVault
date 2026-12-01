package com.tiktokdownloader.app.ui

import android.app.DownloadManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.BackHandler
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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import coil.compose.AsyncImage
import com.tiktokdownloader.app.data.DOWNLOAD_NOT_FOUND
import com.tiktokdownloader.app.data.DownloadFormat
import com.tiktokdownloader.app.data.DownloadOutcome
import com.tiktokdownloader.app.data.DownloadPhase
import com.tiktokdownloader.app.data.DownloadPreview
import com.tiktokdownloader.app.data.DownloadSnapshot
import com.tiktokdownloader.app.data.DownloadSource
import com.tiktokdownloader.app.data.HdDownloadRepository
import com.tiktokdownloader.app.data.Platform
import com.tiktokdownloader.app.data.aggregateOutcome
import com.tiktokdownloader.app.data.mergeSnapshots
import com.tiktokdownloader.app.data.mimeTypeFor
import com.tiktokdownloader.app.data.toSnapshot
import com.tiktokdownloader.app.ui.components.brandColor
import com.tiktokdownloader.app.ui.theme.LocalAppColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
internal fun DownloadScreen(
    platform: Platform,
    source: DownloadSource,
    label: String,
    preview: DownloadPreview,
    onBack: () -> Unit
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
                            source.ids.map { id -> querySnapshot(manager, id) }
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
            }
        }
    }

    val state = mergeSnapshots(snapshots)
    val status = state.status
    val progress = state.progress
    val bytes = state.bytes
    val total = state.total
    val fileName = state.fileName ?: label
    val localUri = state.localUri

    // Fondo estatico: la animacion infinita gastaba bateria sin aportar informacion.
    val background = Brush.linearGradient(
        colors = listOf(colors.background, colors.surface, accent.copy(alpha = 0.18f))
    )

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
                    contentDescription = "Volver",
                    tint = colors.textPrimary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Descarga",
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleLarge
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
                    text = statusLabel(outcome, status, cancelled, state.phase),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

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
                        text = if (outcome == DownloadOutcome.DONE) "100%" else "$progress%",
                        color = stateColor,
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = readableSize(context, if (total > 0) total else bytes),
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
                Text("Abrir", style = MaterialTheme.typography.labelLarge)
            }

            Spacer(modifier = Modifier.width(12.dp))

            OutlinedButton(
                onClick = {
                    cancelDownload(context, source)
                    cancelled = true
                    Toast.makeText(context, "Descarga cancelada", Toast.LENGTH_SHORT).show()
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
                    text = "Cancelar",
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
                text = "Volver al inicio",
                color = colors.textPrimary,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

/**
 * Abre el archivo con una URI `content://`.
 *
 * Para descargas del sistema se pregunta al DownloadManager por su URI publica;
 * `COLUMN_LOCAL_URI` devuelve `file://` y lanzaba FileUriExposedException en
 * Android 7+.
 */
private fun openDownloadedFile(
    context: Context,
    source: DownloadSource,
    localUri: String?,
    fileName: String
) {
    val uri = when (source) {
        is DownloadSource.System -> {
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            source.ids.firstOrNull()?.let(manager::getUriForDownloadedFile)
        }

        is DownloadSource.Hd -> localUri?.takeIf { it.isNotBlank() }?.let(Uri::parse)
    }
    if (uri == null) {
        Toast.makeText(context, "El archivo aún no está listo", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mimeTypeFor(fileName))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        intent.clipData = ClipData.newRawUri("", uri)
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "No hay app para abrir este archivo", Toast.LENGTH_SHORT).show()
    }
}

private fun cancelDownload(context: Context, source: DownloadSource) {
    when (source) {
        is DownloadSource.System -> {
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            source.ids.forEach(manager::remove)
        }

        is DownloadSource.Hd -> HdDownloadRepository.cancel(source.jobId)
    }
}

@Composable
private fun DownloadPreviewCard(preview: DownloadPreview) {
    val colors = LocalAppColors.current
    var videoView by remember { mutableStateOf<VideoView?>(null) }
    var videoFailed by remember { mutableStateOf(false) }
    val videoUrl = preview.videoUrl
    val showVideo = (preview.format == DownloadFormat.VIDEO || preview.format == DownloadFormat.AUDIO) &&
        !videoUrl.isNullOrBlank() && !videoFailed

    LaunchedEffect(videoUrl) {
        videoFailed = false
    }

    DisposableEffect(showVideo) {
        onDispose {
            videoView?.stopPlayback()
            videoView = null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(160.dp)
            .clip(MaterialTheme.shapes.medium)
            .background(colors.surfaceElevated),
        contentAlignment = Alignment.Center
    ) {
        val imageUrl = preview.imageUrl
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = "Portada de la descarga",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.linearGradient(
                            listOf(colors.primary, colors.primaryAction, colors.accent)
                        )
                    )
            )
        }

        if (showVideo) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setOnPreparedListener { player ->
                            player.isLooping = true
                            player.setVolume(0f, 0f)
                            start()
                        }
                        setOnErrorListener { _, _, _ ->
                            videoFailed = true
                            true
                        }
                        setVideoURI(Uri.parse(videoUrl))
                    }
                },
                update = { view -> videoView = view }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f))
                    )
                )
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
                text = when (preview.format) {
                    DownloadFormat.VIDEO -> "MP4"
                    DownloadFormat.IMAGE -> "IMAGEN"
                    DownloadFormat.AUDIO -> "MP3"
                },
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

private fun querySnapshot(manager: DownloadManager, id: Long): DownloadSnapshot {
    val cursor = manager.query(DownloadManager.Query().setFilterById(id))
        ?: return DownloadSnapshot(status = DOWNLOAD_NOT_FOUND)
    return cursor.use { c ->
        if (!c.moveToFirst()) {
            DownloadSnapshot(status = DOWNLOAD_NOT_FOUND)
        } else {
            fun intValue(name: String): Int? {
                val index = c.getColumnIndex(name)
                return if (index >= 0) c.getInt(index) else null
            }

            fun longValue(name: String): Long? {
                val index = c.getColumnIndex(name)
                return if (index >= 0) c.getLong(index) else null
            }

            fun textValue(name: String): String? {
                val index = c.getColumnIndex(name)
                return if (index >= 0) c.getString(index) else null
            }

            val downloaded = longValue(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR) ?: 0L
            val total = longValue(DownloadManager.COLUMN_TOTAL_SIZE_BYTES) ?: 0L
            val rawStatus = intValue(DownloadManager.COLUMN_STATUS) ?: DOWNLOAD_NOT_FOUND
            DownloadSnapshot(
                status = rawStatus,
                progress = if (rawStatus == DownloadManager.STATUS_SUCCESSFUL) {
                    100
                } else if (total > 0) {
                    (downloaded * 100 / total).toInt().coerceIn(0, 100)
                } else 0,
                bytes = downloaded,
                total = total,
                fileName = textValue(DownloadManager.COLUMN_TITLE),
                localUri = textValue(DownloadManager.COLUMN_LOCAL_URI)
            )
        }
    }
}

private fun statusLabel(
    outcome: DownloadOutcome,
    status: Int,
    cancelled: Boolean,
    phase: DownloadPhase
): String = when {
    cancelled -> "Descarga cancelada"
    outcome == DownloadOutcome.NOT_FOUND -> "Descarga no encontrada"
    outcome == DownloadOutcome.FAILED -> "Error en la descarga"
    outcome == DownloadOutcome.DONE -> "¡Descarga completada!"
    outcome == DownloadOutcome.PAUSED -> "Descarga en pausa"
    phase == DownloadPhase.POST_PROCESSING -> "Uniendo audio y vídeo..."
    status == DownloadManager.STATUS_PAUSED -> "Descarga en pausa"
    status == DownloadManager.STATUS_PENDING -> "Preparando descarga..."
    else -> "Descargando..."
}

private fun readableSize(context: Context, bytes: Long): String =
    Formatter.formatFileSize(context, bytes)
