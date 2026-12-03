package io.github.ricker72.clipvault.ui

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.AllowedHosts
import io.github.ricker72.clipvault.data.DownloadFormat
import io.github.ricker72.clipvault.data.DownloadLauncher
import io.github.ricker72.clipvault.data.DownloadMedia
import io.github.ricker72.clipvault.data.DownloadPreview
import io.github.ricker72.clipvault.data.DownloadSource
import io.github.ricker72.clipvault.data.FacebookNativeResolver
import io.github.ricker72.clipvault.data.FacebookResolver
import io.github.ricker72.clipvault.data.MOBILE_AGENT
import io.github.ricker72.clipvault.data.NativeFallbackPolicy
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.PlatformResolverRegistry
import io.github.ricker72.clipvault.data.ResolveEngine
import io.github.ricker72.clipvault.data.ResolveOutcome
import io.github.ricker72.clipvault.data.TikTokNativeResolver
import io.github.ricker72.clipvault.data.VideoQuality
import io.github.ricker72.clipvault.data.YouTubeResolver
import io.github.ricker72.clipvault.data.buildDownloadPreview
import io.github.ricker72.clipvault.data.detectPlatform
import io.github.ricker72.clipvault.data.extractSingleUrl
import io.github.ricker72.clipvault.data.extractUrl
import io.github.ricker72.clipvault.data.mediaFileName
import io.github.ricker72.clipvault.data.platformUserAgent
import io.github.ricker72.clipvault.service.HdDownloadRequest
import io.github.ricker72.clipvault.service.HdDownloadService
import io.github.ricker72.clipvault.ui.components.EmptyState
import io.github.ricker72.clipvault.ui.components.LinkInput
import io.github.ricker72.clipvault.ui.components.PlatformSelectorRow
import io.github.ricker72.clipvault.ui.components.PrimaryActionButton
import io.github.ricker72.clipvault.ui.components.brandColor
import io.github.ricker72.clipvault.ui.components.preview.PreviewSection
import io.github.ricker72.clipvault.ui.theme.appTween
import io.github.ricker72.clipvault.ui.theme.LocalAppColors
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@Composable
internal fun HomeScreen(
    initialUrl: String? = null,
    youtubeResolver: YouTubeResolver,
    onDownloadStarted: (Platform, DownloadSource, String, DownloadPreview) -> Unit,
    onRequestNotifications: () -> Unit = {},
    onRequestStorage: () -> Unit = {},
    autoDetectClipboard: Boolean = true,
    nativeFallback: NativeFallbackPolicy = NativeFallbackPolicy.ASK,
    onNativeFallbackChange: (NativeFallbackPolicy) -> Unit = {},
    testRegistry: PlatformResolverRegistry? = null
) {
    val colors = LocalAppColors.current
    var platform by rememberSaveable { mutableStateOf(Platform.TIKTOK) }
    var url by rememberSaveable { mutableStateOf(initialUrl.orEmpty()) }
    var isResolving by remember { mutableStateOf(false) }
    var media by rememberSaveable { mutableStateOf<DownloadMedia?>(null) }
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    var initialUrlApplied by rememberSaveable { mutableStateOf(false) }
    var clipboardDone by rememberSaveable { mutableStateOf(false) }
    var notificationRequested by rememberSaveable { mutableStateOf(false) }
    var resolveJob by remember { mutableStateOf<Job?>(null) }
    var resolveRequestId by remember { mutableIntStateOf(0) }
    var pendingFallback by remember { mutableStateOf<PendingFallback?>(null) }
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    val accent = platform.brandColor
    val deviceUserAgent = MOBILE_AGENT
    val registry = testRegistry ?: remember(deviceUserAgent, youtubeResolver) {
        val facebookAgent = platformUserAgent(Platform.FACEBOOK, deviceUserAgent)
        PlatformResolverRegistry(
            youtube = youtubeResolver,
            facebook = FacebookResolver(facebookAgent),
            tiktokNative = TikTokNativeResolver(),
            facebookNative = FacebookNativeResolver(facebookAgent)
        )
    }

    fun ensureNotifications() {
        if (!notificationRequested) {
            notificationRequested = true
            onRequestNotifications()
        }
    }

    fun switchPlatform(target: Platform) {
        if (target == platform) return
        resolveJob?.cancel()
        isResolving = false
        media = null
        pendingFallback = null
        platform = target
    }

    fun readClipboardText(): String? = runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = clipboard?.primaryClip
        if (clip != null && clip.itemCount > 0) {
            clip.getItemAt(0).coerceToText(context)?.toString()?.trim()
        } else {
            null
        }
    }.getOrNull()

    fun resolveMedia(raw: String) {
        if (raw.isBlank()) {
            Toast.makeText(context, "Pega un enlace de ${platform.displayName}", Toast.LENGTH_SHORT).show()
            return
        }
        // La plataforma detectada manda: validar y resolver con ella, no con la
        // seleccion previa (que puede haberse quedado atras al pegar un enlace).
        val target = detectPlatform(raw) ?: platform
        val link = target.extractUrl(raw)
        if (link == null) {
            Toast.makeText(context, "Pega un enlace de ${target.displayName} válido", Toast.LENGTH_SHORT).show()
            return
        }
        if (target != platform) switchPlatform(target)
        keyboardController?.hide()
        // Una sola resolucion viva: si el usuario pulsa varias veces, gana la ultima.
        val requestId = resolveRequestId + 1
        resolveRequestId = requestId
        resolveJob?.cancel()
        isResolving = true
        media = null
        pendingFallback = null
        val chain = registry.chain(target)
        resolveJob = scope.launch {
            try {
                when (val outcome = chain.resolve(link, nativeFallback)) {
                    is ResolveOutcome.Success -> {
                        // Si otra resolucion tomo el relevo, esta ya no debe pintar nada.
                        if (!isActive) return@launch
                        media = outcome.media
                        if (outcome.engine == ResolveEngine.NATIVE) {
                            Toast.makeText(context, "Método propio aplicado", Toast.LENGTH_SHORT).show()
                        }
                        if (!outcome.media.hasVideo && !outcome.media.hasImages && !outcome.media.hasAudio) {
                            Toast.makeText(context, "No se encontraron medios en ese enlace", Toast.LENGTH_LONG).show()
                        }
                    }
                    ResolveOutcome.FallbackAvailable -> {
                        if (!isActive) return@launch
                        media = null
                        pendingFallback = PendingFallback(link, target)
                    }
                    is ResolveOutcome.Failed -> {
                        if (!isActive) return@launch
                        media = null
                        Toast.makeText(
                            context,
                            outcome.error.message ?: "Error al procesar el enlace",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                // Solo la resolucion vigente apaga el indicador; una cancelada
                // por otra mas nueva ya no debe tocar este estado.
                if (requestId == resolveRequestId) {
                    isResolving = false
                }
            }
        }
    }

    fun applyFallback(pending: PendingFallback, rememberDecision: Boolean) {
        pendingFallback = null
        if (rememberDecision) onNativeFallbackChange(NativeFallbackPolicy.ALLOW)
        keyboardController?.hide()
        val requestId = resolveRequestId + 1
        resolveRequestId = requestId
        resolveJob?.cancel()
        isResolving = true
        media = null
        val chain = registry.chain(pending.target)
        resolveJob = scope.launch {
            try {
                when (val outcome = chain.resolveNative(pending.link)) {
                    is ResolveOutcome.Success -> {
                        if (!isActive) return@launch
                        media = outcome.media
                        Toast.makeText(context, "Método propio aplicado", Toast.LENGTH_SHORT).show()
                    }
                    is ResolveOutcome.Failed -> {
                        if (!isActive) return@launch
                        media = null
                        Toast.makeText(
                            context,
                            outcome.error.message ?: "El método propio tampoco pudo resolver el enlace",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    ResolveOutcome.FallbackAvailable -> Unit
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } finally {
                if (requestId == resolveRequestId) {
                    isResolving = false
                }
            }
        }
    }

    fun refuseFallback(rememberDecision: Boolean) {
        pendingFallback = null
        if (rememberDecision) onNativeFallbackChange(NativeFallbackPolicy.DENY)
        Toast.makeText(
            context,
            "Puedes activar el método propio en Ajustes › Descargas",
            Toast.LENGTH_LONG
        ).show()
    }

    fun pasteAndResolve() {
        val pasted = readClipboardText()
        if (pasted.isNullOrBlank()) {
            Toast.makeText(context, "Portapapeles vacío", Toast.LENGTH_SHORT).show()
            return
        }
        url = pasted
        detectPlatform(pasted)?.let(::switchPlatform)
        Toast.makeText(context, "Enlace pegado ✓", Toast.LENGTH_SHORT).show()
        resolveMedia(pasted)
    }

    LaunchedEffect(initialUrl) {
        if (!initialUrlApplied && !initialUrl.isNullOrBlank()) {
            initialUrlApplied = true
            url = initialUrl
            detectPlatform(initialUrl)?.let(::switchPlatform)
        }
    }

    // El portapapeles solo prellena: nunca navega ni descarga por su cuenta.
    LaunchedEffect(Unit) {
        if (!autoDetectClipboard || clipboardDone) return@LaunchedEffect
        clipboardDone = true
        if (url.isNotBlank()) return@LaunchedEffect
        val text = readClipboardText() ?: return@LaunchedEffect
        val detected = detectPlatform(text) ?: return@LaunchedEffect
        val link = extractSingleUrl(text) ?: return@LaunchedEffect
        url = link
        switchPlatform(detected)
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
        val allowedHosts = AllowedHosts.forPlatform(platform)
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
        val allowedHosts = AllowedHosts.forPlatform(platform)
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
        val allowedHosts = AllowedHosts.forPlatform(platform)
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppLogo(size = 44.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Videos · Imágenes · MP3",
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

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "Descarga sin marca de agua",
                color = colors.textPrimary,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = "Elige la plataforma, pega el enlace y descarga.",
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 6.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            PlatformSelectorRow(
                selected = platform,
                onSelect = ::switchPlatform
            )

            Spacer(modifier = Modifier.height(20.dp))

            LinkInput(
                value = url,
                onValueChange = { text ->
                    url = text
                    if (text.isBlank()) media = null
                    detectPlatform(text)?.let(::switchPlatform)
                },
                placeholder = "Pega el enlace de ${platform.displayName} aquí...",
                label = "Enlace de ${platform.displayName}",
                accent = accent,
                enabled = !isResolving,
                onDone = { resolveMedia(url) },
                modifier = Modifier.testTag("home_link_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = ::pasteAndResolve,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = MaterialTheme.shapes.medium,
                    enabled = !isResolving
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = colors.textPrimary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pegar", color = colors.textPrimary, style = MaterialTheme.typography.labelLarge)
                }

                PrimaryActionButton(
                    text = "Vista previa",
                    onClick = { resolveMedia(url) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_preview_button"),
                    icon = null,
                    enabled = !isResolving && url.isNotBlank()
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            val current = media
            if (current != null) {
                PreviewSection(
                    media = current,
                    platform = platform,
                    onDownloadVideo = ::enqueueVideo,
                    onDownloadAudio = ::enqueueAudio,
                    onDownloadImages = ::enqueueImages
                )
            } else {
                EmptyState(
                    title = "Pega un enlace para ver la vista previa",
                    subtitle = "${platform.displayName} · sin marca de agua"
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
        }

        LoadingOverlay(visible = isResolving, accent = accent)

        if (showPrivacy) {
            PrivacyDialog(onDismiss = { showPrivacy = false })
        }

        pendingFallback?.let { pending ->
            FallbackConsentDialog(
                onAllow = { rememberDecision -> applyFallback(pending, rememberDecision) },
                onDeny = { rememberDecision -> refuseFallback(rememberDecision) },
                onDismiss = { refuseFallback(rememberDecision = false) }
            )
        }
    }
}

/** Enlace que espera la autorización para probar el método propio. */
private data class PendingFallback(
    val link: String,
    val target: Platform
)

@Composable
internal fun LoadingOverlay(visible: Boolean, accent: Color) {
    val colors = LocalAppColors.current
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = appTween<Float>()),
        exit = fadeOut(animationSpec = appTween<Float>())
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background.copy(alpha = 0.82f))
                .semantics { liveRegion = LiveRegionMode.Polite },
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
