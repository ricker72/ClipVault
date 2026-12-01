package com.tiktokdownloader.app.ui

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.text.format.Formatter
import android.widget.Toast
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.tiktokdownloader.app.data.AllowedHosts
import com.tiktokdownloader.app.data.DownloadFormat
import com.tiktokdownloader.app.data.DownloadLauncher
import com.tiktokdownloader.app.data.DownloadMedia
import com.tiktokdownloader.app.data.DownloadPreview
import com.tiktokdownloader.app.data.DownloadSource
import com.tiktokdownloader.app.data.FacebookResolver
import com.tiktokdownloader.app.data.MOBILE_AGENT
import com.tiktokdownloader.app.data.Platform
import com.tiktokdownloader.app.data.VerificationRequiredException
import com.tiktokdownloader.app.data.VideoQuality
import com.tiktokdownloader.app.data.YouTubeResolver
import com.tiktokdownloader.app.data.buildDownloadPreview
import com.tiktokdownloader.app.data.extractUrl
import com.tiktokdownloader.app.data.mediaFileName
import com.tiktokdownloader.app.data.platformUserAgent
import com.tiktokdownloader.app.data.resolver
import com.tiktokdownloader.app.service.HdDownloadRequest
import com.tiktokdownloader.app.service.HdDownloadService
import com.tiktokdownloader.app.ui.components.EmptyState
import com.tiktokdownloader.app.ui.components.FormatCard
import com.tiktokdownloader.app.ui.components.LinkInput
import com.tiktokdownloader.app.ui.components.SectionHeader
import com.tiktokdownloader.app.ui.components.brandColor
import com.tiktokdownloader.app.ui.components.headline
import com.tiktokdownloader.app.ui.components.tagline
import com.tiktokdownloader.app.ui.theme.LocalAppColors
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
internal fun DownloadHubScreen(
    platform: Platform,
    initialUrl: String? = null,
    youtubeResolver: YouTubeResolver,
    onBack: () -> Unit,
    onDownloadStarted: (Platform, DownloadSource, String, DownloadPreview) -> Unit,
    onRequestNotifications: () -> Unit = {},
    onRequestStorage: () -> Unit = {}
) {
    val colors = LocalAppColors.current
    var url by rememberSaveable(platform) { mutableStateOf(initialUrl.orEmpty()) }
    var isResolving by remember(platform) { mutableStateOf(false) }
    var media by rememberSaveable(platform) { mutableStateOf<DownloadMedia?>(null) }
    var showPreviewDialog by rememberSaveable(platform) { mutableStateOf(false) }
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    var initialUrlConsumed by rememberSaveable(platform) { mutableStateOf(false) }
    var notificationRequested by rememberSaveable(platform) { mutableStateOf(false) }
    var resolveJob by remember { mutableStateOf<Job?>(null) }
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    val accent = platform.brandColor
    val deviceUserAgent = MOBILE_AGENT
    val resolver = remember(platform, youtubeResolver, deviceUserAgent) {
        platform.resolver(
            youtube = youtubeResolver,
            facebook = FacebookResolver(platformUserAgent(Platform.FACEBOOK, deviceUserAgent))
        )
    }
    val allowedHosts = remember(platform) { AllowedHosts.forPlatform(platform) }

    fun ensureNotifications() {
        if (!notificationRequested) {
            notificationRequested = true
            onRequestNotifications()
        }
    }

    BackHandler(onBack = onBack)

    fun resolveMedia(raw: String) {
        if (raw.isBlank()) {
            Toast.makeText(context, "Pega un enlace de ${platform.displayName}", Toast.LENGTH_SHORT).show()
            return
        }
        val link = platform.extractUrl(raw)
        if (link == null) {
            Toast.makeText(context, "Pega un enlace de ${platform.displayName} válido", Toast.LENGTH_SHORT).show()
            return
        }
        keyboardController?.hide()
        // Una sola resolucion viva: si el usuario pulsa varias veces, gana la ultima.
        resolveJob?.cancel()
        isResolving = true
        media = null
        resolveJob = scope.launch {
            try {
                val result = resolver.resolve(link)
                // Si otra resolucion tomo el relevo, esta ya no debe pintar nada.
                if (!isActive) return@launch
                media = result
                if (!result.hasVideo && !result.hasImages) {
                    Toast.makeText(context, "No se encontraron medios en ese enlace", Toast.LENGTH_LONG).show()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: VerificationRequiredException) {
                media = null
                Toast.makeText(
                    context,
                    e.message ?: "El servicio pide una verificación",
                    Toast.LENGTH_LONG
                ).show()
            } catch (e: Exception) {
                media = null
                Toast.makeText(context, e.message ?: "Error al procesar el enlace", Toast.LENGTH_LONG).show()
            } finally {
                // Si ya hay otra resolucion activa, no apagamos su indicador.
                isResolving = resolveJob?.isActive == true
            }
        }
    }

    LaunchedEffect(platform, initialUrl) {
        if (!initialUrlConsumed && !initialUrl.isNullOrBlank()) {
            initialUrlConsumed = true
            url = initialUrl
            resolveMedia(initialUrl)
        }
    }

    fun notifyEnqueueError(error: Throwable) {
        Toast.makeText(
            context,
            error.message ?: "No se pudo iniciar la descarga",
            Toast.LENGTH_LONG
        ).show()
    }

    fun enqueueVideo(quality: VideoQuality) {
        ensureNotifications()
        val current = media ?: return
        val fileName = mediaFileName(platform, DownloadFormat.VIDEO, "mp4", System.currentTimeMillis())
        if (quality.requiresMux) {
            val missing = Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) != PackageManager.PERMISSION_GRANTED
            if (missing) {
                onRequestStorage()
                Toast.makeText(
                    context,
                    "Concede permiso de almacenamiento y vuelve a pulsar descargar",
                    Toast.LENGTH_LONG
                ).show()
                return
            }
            val jobId = UUID.randomUUID().toString()
            HdDownloadService.start(
                context,
                HdDownloadRequest(
                    jobId = jobId,
                    platformName = platform.name,
                    fileName = fileName,
                    label = "Video ${quality.label}",
                    videoUrl = quality.videoUrl,
                    audioUrl = quality.audioUrl!!,
                    sizeBytes = quality.sizeBytes
                )
            )
            onDownloadStarted(
                platform,
                DownloadSource.Hd(jobId),
                "Video ${quality.label}",
                buildDownloadPreview(current, DownloadFormat.VIDEO)
            )
        } else {
            DownloadLauncher.enqueue(
                context, quality.videoUrl, fileName, "Video ${quality.label} de ${platform.displayName}", allowedHosts
            ).onSuccess { id ->
                onDownloadStarted(
                    platform,
                    DownloadSource.System(listOf(id)),
                    "Video ${quality.label}",
                    buildDownloadPreview(current, DownloadFormat.VIDEO)
                )
            }.onFailure(::notifyEnqueueError)
        }
    }

    fun enqueueImages() {
        val current = media ?: return
        val urls = current.imageUrls.ifEmpty { listOfNotNull(current.posterUrl) }
        if (urls.isEmpty()) return
        ensureNotifications()
        val timestamp = System.currentTimeMillis()
        val ids = mutableListOf<Long>()
        urls.forEachIndexed { index, imageUrl ->
            DownloadLauncher.enqueue(
                context,
                imageUrl,
                mediaFileName(platform, DownloadFormat.IMAGE, "jpg", timestamp, index + 1),
                "Imagen ${index + 1} de ${urls.size}",
                allowedHosts
            ).onSuccess { ids += it }.onFailure(::notifyEnqueueError)
        }
        if (ids.isNotEmpty()) {
            onDownloadStarted(
                platform,
                DownloadSource.System(ids),
                "Imágenes (${urls.size})",
                buildDownloadPreview(current, DownloadFormat.IMAGE, urls.first())
            )
        }
    }

    fun enqueueAudio() {
        val current = media ?: return
        val mp3Url = current.mp3Url ?: return
        ensureNotifications()
        DownloadLauncher.enqueue(
            context,
            mp3Url,
            mediaFileName(platform, DownloadFormat.AUDIO, current.audioExtension, System.currentTimeMillis()),
            "Audio MP3 de ${platform.displayName}",
            allowedHosts
        ).onSuccess { id ->
            onDownloadStarted(
                platform,
                DownloadSource.System(listOf(id)),
                "Audio MP3",
                buildDownloadPreview(current, DownloadFormat.AUDIO)
            )
        }.onFailure(::notifyEnqueueError)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Cambiar plataforma",
                        tint = colors.textPrimary
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TikTok Downloader",
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${platform.tagline} · ${platform.displayName}",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(onClick = { showPrivacy = true }) {
                    Icon(
                        Icons.Rounded.PrivacyTip,
                        contentDescription = "Política de privacidad",
                        tint = colors.textPrimary
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = platform.headline,
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Pega un enlace, mira la vista previa y elige el formato.",
                    color = colors.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 6.dp)
                )

                Spacer(modifier = Modifier.height(20.dp))

                LinkInput(
                    value = url,
                    onValueChange = {
                        url = it
                        if (it.isBlank()) media = null
                    },
                    placeholder = "Pega el enlace de ${platform.displayName} aquí...",
                    label = "Enlace de ${platform.displayName}",
                    accent = accent,
                    enabled = !isResolving,
                    onDone = { resolveMedia(url) }
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = clipboard.primaryClip
                            if (clip != null && clip.itemCount > 0) {
                                val pasted = clip.getItemAt(0).coerceToText(context).toString().trim()
                                url = pasted
                                Toast.makeText(context, "Enlace pegado ✓", Toast.LENGTH_SHORT).show()
                                resolveMedia(pasted)
                            } else {
                                Toast.makeText(context, "Portapapeles vacío", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp),
                        shape = MaterialTheme.shapes.medium,
                        enabled = !isResolving,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.surfaceElevated,
                            contentColor = colors.textPrimary,
                            disabledContainerColor = colors.surface,
                            disabledContentColor = colors.textSecondary
                        )
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = colors.textPrimary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pegar", style = MaterialTheme.typography.labelLarge)
                    }

                    OutlinedButton(
                        onClick = { resolveMedia(url) },
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp),
                        shape = MaterialTheme.shapes.medium,
                        enabled = !isResolving && url.isNotBlank()
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = accent)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Vista previa", color = colors.textPrimary, style = MaterialTheme.typography.labelLarge)
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                val current = media
                if (current != null) {
                    PreviewCard(
                        media = current,
                        platform = platform,
                        accent = accent,
                        onPlay = { showPreviewDialog = true }
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    SectionHeader(title = "Descargar como", subtitle = "Elige calidad y formato")

                    Spacer(modifier = Modifier.height(10.dp))

                    val qualities = current.videoQualities.ifEmpty {
                        listOfNotNull(current.videoUrl?.let {
                            VideoQuality(label = "Video", height = 0, videoUrl = it)
                        })
                    }
                    qualities.forEach { quality ->
                        FormatCard(
                            icon = Icons.Rounded.Download,
                            label = "Video ${quality.label}",
                            detail = qualityDetail(quality, context),
                            color = accent,
                            enabled = true,
                            onClick = { enqueueVideo(quality) }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    if (platform == Platform.TIKTOK) {
                        FormatCard(
                            icon = Icons.Rounded.Image,
                            label = "Imágenes",
                            detail = "${current.imageUrls.size} disponible(s)",
                            color = colors.accent,
                            enabled = current.hasImages,
                            onClick = ::enqueueImages
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    FormatCard(
                        icon = Icons.Rounded.Audiotrack,
                        label = "Audio MP3",
                        detail = "Extrae el audio",
                        color = colors.primary,
                        enabled = current.hasAudio,
                        onClick = ::enqueueAudio
                    )
                } else {
                    EmptyState(
                        title = "Pega un enlace para ver la vista previa",
                        subtitle = "TikTok, YouTube o Facebook · sin marca de agua"
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        }

        LoadingOverlay(visible = isResolving, accent = accent)

        val previewUrl = media?.previewUrl
        if (showPreviewDialog && previewUrl != null) {
            PreviewPlayerDialog(
                videoUrl = previewUrl,
                onDismiss = { showPreviewDialog = false }
            )
        }

        if (showPrivacy) {
            PrivacyDialog(onDismiss = { showPrivacy = false })
        }
    }
}

@Composable
private fun PreviewCard(
    media: DownloadMedia,
    platform: Platform,
    accent: Color,
    onPlay: () -> Unit
) {
    val colors = LocalAppColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = colors.surface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        ) {
            val poster = media.previewImageUrl
            if (poster != null) {
                AsyncImage(
                    model = poster,
                    contentDescription = "Portada del video",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(accent, colors.primary)))
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                        )
                    )
            )

            IconButton(
                onClick = onPlay,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.92f))
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "Reproducir vista previa",
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(16.dp)
            ) {
                media.author?.let {
                    Text(
                        text = it,
                        color = accent,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Text(
                    text = media.title ?: "Video de ${platform.displayName}",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                media.duration?.let {
                    Text(
                        text = it,
                        color = Color.White.copy(alpha = 0.75f),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

private fun qualityDetail(quality: VideoQuality, context: Context): String {
    val size = if (quality.sizeBytes > 0L) {
        Formatter.formatShortFileSize(context, quality.sizeBytes)
    } else {
        "Tamaño variable"
    }
    return if (quality.requiresMux) "$size · HD con audio" else "$size · listo para descargar"
}

/** Vista previa silenciada en bucle; libera el reproductor al cerrar el dialogo. */
@Composable
private fun PreviewPlayerDialog(videoUrl: String, onDismiss: () -> Unit) {
    val colors = LocalAppColors.current
    var videoView by remember(videoUrl) { mutableStateOf<VideoView?>(null) }

    DisposableEffect(videoUrl) {
        onDispose {
            videoView?.stopPlayback()
            videoView = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = colors.surface)
        ) {
            Box {
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp),
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            setVideoURI(Uri.parse(videoUrl))
                            setOnPreparedListener { player ->
                                player.isLooping = true
                                player.setVolume(0f, 0f)
                                player.start()
                            }
                        }
                    },
                    update = { view -> videoView = view }
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Cerrar vista previa",
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingOverlay(visible: Boolean, accent: Color) {
    val colors = LocalAppColors.current
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background.copy(alpha = 0.82f)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = accent)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Buscando el video...",
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
