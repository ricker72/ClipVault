package io.github.ricker72.clipvault.ui

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.PrivacyTip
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
import io.github.ricker72.clipvault.App
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.AllowedHosts
import io.github.ricker72.clipvault.data.DownloadFormat
import io.github.ricker72.clipvault.data.DownloadLabelSpec
import io.github.ricker72.clipvault.data.DownloadLauncher
import io.github.ricker72.clipvault.data.DownloadMedia
import io.github.ricker72.clipvault.data.DownloadPreview
import io.github.ricker72.clipvault.data.DownloadRegistry
import io.github.ricker72.clipvault.data.DownloadSource
import io.github.ricker72.clipvault.data.MediaFile
import io.github.ricker72.clipvault.data.ExternalFallbackPolicy
import io.github.ricker72.clipvault.data.facebook.FacebookResolver
import io.github.ricker72.clipvault.data.MOBILE_AGENT
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.QuickEnqueueUseCase
import io.github.ricker72.clipvault.data.storage.SaveDestination
import io.github.ricker72.clipvault.data.PlatformResolverRegistry
import io.github.ricker72.clipvault.data.ResolveEngine
import io.github.ricker72.clipvault.data.ResolveOutcome
import io.github.ricker72.clipvault.data.TikTokNativeResolver
import io.github.ricker72.clipvault.data.VideoQuality
import io.github.ricker72.clipvault.data.FacebookUrlNormalizer
import io.github.ricker72.clipvault.data.TikTokUrlNormalizer
import io.github.ricker72.clipvault.data.YouTubeResolver
import io.github.ricker72.clipvault.data.buildDownloadPreview
import io.github.ricker72.clipvault.data.downloadRecord
import io.github.ricker72.clipvault.data.imageExtensionFromUrl
import io.github.ricker72.clipvault.data.detectPlatform
import io.github.ricker72.clipvault.data.extractSingleUrl
import io.github.ricker72.clipvault.data.extractUrl
import io.github.ricker72.clipvault.data.isUsable
import io.github.ricker72.clipvault.data.mediaFileName
import io.github.ricker72.clipvault.service.HdDownloadRequest
import io.github.ricker72.clipvault.service.HdDownloadService
import io.github.ricker72.clipvault.ui.components.EmptyState
import io.github.ricker72.clipvault.ui.components.LinkInput
import io.github.ricker72.clipvault.ui.components.PlatformSelectorRow
import io.github.ricker72.clipvault.ui.components.PrimaryActionButton
import io.github.ricker72.clipvault.ui.components.brandColor
import io.github.ricker72.clipvault.ui.components.preview.PreviewSection
import io.github.ricker72.clipvault.ui.FallbackConsentDialog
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
    onDownloadStarted: (
        Platform,
        DownloadSource,
        DownloadLabelSpec,
        DownloadPreview,
        String
    ) -> Unit,
    onOpenVideoPlayer: (io.github.ricker72.clipvault.data.MediaFile, io.github.ricker72.clipvault.Screen) -> Unit = { _, _ -> },
    onRequestNotifications: () -> Unit = {},
    onRequestStorage: () -> Unit = {},
    autoDetectClipboard: Boolean = true,
    externalFallback: ExternalFallbackPolicy = ExternalFallbackPolicy.ASK,
    onExternalFallbackChange: (ExternalFallbackPolicy) -> Unit = {},
    testRegistry: PlatformResolverRegistry? = null
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    fun showToast(message: CharSequence, duration: Int) {
        Handler(Looper.getMainLooper()).post {
            Toast.makeText(context, message, duration).show()
        }
    }
    var platform by rememberSaveable { mutableStateOf(Platform.TIKTOK) }
    var url by rememberSaveable { mutableStateOf(initialUrl.orEmpty()) }
    var isResolving by remember { mutableStateOf(false) }
    // El resultado de red no forma parte del estado restaurable de la pantalla;
    // mantenerlo en remember evita que el Saver intercepte la publicación del
    // resultado durante las pruebas y al recrear la actividad.
    var media by remember { mutableStateOf<DownloadMedia?>(null) }
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    var initialUrlApplied by rememberSaveable { mutableStateOf(false) }
    var clipboardDone by rememberSaveable { mutableStateOf(false) }
    var notificationRequested by rememberSaveable { mutableStateOf(false) }
    var resolveJob by remember { mutableStateOf<Job?>(null) }
    var resolveRequestId by remember { mutableIntStateOf(0) }
    var pendingFallback by remember { mutableStateOf<PendingFallback?>(null) }
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    val accent = platform.brandColor
    val deviceUserAgent = MOBILE_AGENT
    val appContext = context.applicationContext
    val updater = if (appContext is App) appContext.getYtDlpUpdater() else null
    val registry = testRegistry ?: remember(deviceUserAgent, youtubeResolver) {
        PlatformResolverRegistry(
            youtube = youtubeResolver,
            tiktokOwn = TikTokNativeResolver(),
            facebookOwn = FacebookResolver(),
            updater = updater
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
            Toast.makeText(
                context,
                context.getString(R.string.toast_paste_link, platform.displayName),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        // La plataforma detectada manda: validar y resolver con ella, no con la
        // seleccion previa (que puede haberse quedado atras al pegar un enlace).
        val target = detectPlatform(raw) ?: platform
        val link = target.extractUrl(raw)
        if (link == null) {
            Toast.makeText(
                context,
                context.getString(R.string.toast_invalid_link, target.displayName),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        if (target != platform) switchPlatform(target)
        keyboardController?.hide()

        // Normalize Facebook and TikTok share URLs before resolution
        val normalizedLink = when (target) {
            Platform.FACEBOOK, Platform.TIKTOK -> link // Will normalize inside coroutine
            else -> link
        }

        // Una sola resolucion viva: si el usuario pulsa varias veces, gana la ultima.
        val requestId = resolveRequestId + 1
        resolveRequestId = requestId
        resolveJob?.cancel()
        isResolving = true
        media = null
        pendingFallback = null
        val chain = registry.chain(target)
        resolveJob = scope.launch {
            // Normalize Facebook and TikTok share URLs inside the coroutine
            val finalLink = when (target) {
                Platform.FACEBOOK -> FacebookUrlNormalizer.normalize(normalizedLink)
                Platform.TIKTOK -> TikTokUrlNormalizer.normalize(normalizedLink)
                else -> normalizedLink
            }

            if (finalLink != normalizedLink) {
                android.util.Log.d("TikTokNormalizer", "Original: $normalizedLink -> Normalized: $finalLink")
            }

            try {
                when (val outcome = chain.resolve(finalLink, externalFallback)) {
                    is ResolveOutcome.Success -> {
                        // Si otra resolucion tomo el relevo, esta ya no debe pintar nada.
                        if (!isActive) return@launch
                        media = outcome.media
                        if (outcome.engine == ResolveEngine.EXTERNAL) {
                            showToast(context.getString(R.string.toast_native_applied), Toast.LENGTH_SHORT)
                        }
                        if (!outcome.media.isUsable) {
                            showToast(context.getString(R.string.toast_no_media), Toast.LENGTH_LONG)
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
                        showToast(context.localizedError(outcome.error), Toast.LENGTH_LONG)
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
        if (rememberDecision) onExternalFallbackChange(ExternalFallbackPolicy.ALLOW)
        keyboardController?.hide()
        val requestId = resolveRequestId + 1
        resolveRequestId = requestId
        resolveJob?.cancel()
        isResolving = true
        media = null
        val chain = registry.chain(pending.target)
        resolveJob = scope.launch {
            try {
                when (val outcome = chain.resolveExternal(pending.link)) {
                    is ResolveOutcome.Success -> {
                        if (!isActive) return@launch
                        media = outcome.media
                        showToast(context.getString(R.string.toast_native_applied), Toast.LENGTH_SHORT)
                    }

                    is ResolveOutcome.Failed -> {
                        if (!isActive) return@launch
                        media = null
                        showToast(context.localizedError(outcome.error), Toast.LENGTH_LONG)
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
        if (rememberDecision) onExternalFallbackChange(ExternalFallbackPolicy.DENY)
        Toast.makeText(
            context,
            context.getString(R.string.toast_native_settings),
            Toast.LENGTH_LONG
        ).show()
    }

    fun pasteAndResolve() {
        val pasted = readClipboardText()
        if (pasted.isNullOrBlank()) {
            Toast.makeText(
                context,
                context.getString(R.string.toast_clipboard_empty),
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        url = pasted
        detectPlatform(pasted)?.let(::switchPlatform)
        Toast.makeText(
            context,
            context.getString(R.string.toast_link_pasted),
            Toast.LENGTH_SHORT
        ).show()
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
            Handler(Looper.getMainLooper()).post {
            Toast.makeText(
                context,
                context.localizedError(error),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun enqueueVideo(quality: VideoQuality, destination: SaveDestination = SaveDestination.PRIVATE_VAULT) {
        ensureNotifications()
        val current = media ?: return
        if (destination == SaveDestination.PRIVATE_VAULT) {
            scope.launch {
                QuickEnqueueUseCase(context).enqueueVideoPrivate(
                    platformName = platform.name,
                    quality = quality,
                    media = current,
                    onDownloadStarted = onDownloadStarted,
                    onError = { error -> Handler(Looper.getMainLooper()).post { Toast.makeText(context, error, Toast.LENGTH_LONG).show() } }
                )
            }
            return
        }
        val spec = DownloadLabelSpec.VideoQuality(quality.label)
        val technical = spec.technicalLabel()
        val fileName = mediaFileName(platform, DownloadFormat.VIDEO, "mp4", System.currentTimeMillis())
        val description = context.getString(
            R.string.download_description_video,
            quality.label,
            platform.displayName
        )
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
                    context.getString(R.string.toast_storage_permission),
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
                    label = technical,
                    labelSpec = spec,
                    videoUrl = quality.videoUrl,
                    audioUrl = quality.audioUrl!!,
                    sizeBytes = quality.sizeBytes
                )
            )
            onDownloadStarted(
                platform,
                DownloadSource.Hd(jobId),
                spec,
                buildDownloadPreview(current, DownloadFormat.VIDEO),
                technical
            )
        } else {
            DownloadLauncher.enqueue(
                context, quality.videoUrl, fileName, description, allowedHosts
            ).onSuccess { id ->
                onDownloadStarted(
                    platform,
                    DownloadSource.System(listOf(id)),
                    spec,
                    buildDownloadPreview(current, DownloadFormat.VIDEO),
                    technical
                )
            }.onFailure(::notifyEnqueueError)
        }
    }

    fun enqueueImages(
        selectedUrls: List<String>,
        destination: SaveDestination = SaveDestination.PRIVATE_VAULT
    ) {
        val current = media ?: return
        val urls = selectedUrls.distinct().filter { it.isNotBlank() }
        if (urls.isEmpty()) return
        if (destination == SaveDestination.PRIVATE_VAULT) {
            scope.launch {
                QuickEnqueueUseCase(context).enqueueImagesPrivate(
                    platformName = platform.name,
                    media = current,
                    imageUrls = urls,
                    onDownloadStarted = onDownloadStarted,
                    onAdditionalDownloadStarted = { imagePlatform, source, spec, preview, label ->
                        DownloadRegistry.add(
                            context,
                            downloadRecord(
                                platform = imagePlatform,
                                source = source,
                                label = label,
                                preview = preview,
                                labelSpec = spec
                            )
                        )
                    },
                    onError = { error ->
                        Handler(Looper.getMainLooper()).post {
                            Toast.makeText(context, error, Toast.LENGTH_LONG).show()
                        }
                    }
                )
            }
            return
        }

        ensureNotifications()
        val allowedHosts = AllowedHosts.forPlatform(platform)
        val timestamp = System.currentTimeMillis()
        val spec = DownloadLabelSpec.Images(urls.size)
        val technical = spec.technicalLabel()
        val ids = mutableListOf<Long>()
        urls.forEachIndexed { index, imageUrl ->
            DownloadLauncher.enqueue(
                context,
                imageUrl,
                mediaFileName(
                    platform,
                    DownloadFormat.IMAGE,
                    imageExtensionFromUrl(imageUrl),
                    timestamp,
                    index + 1
                ),
                context.getString(R.string.download_description_image, index + 1, urls.size),
                allowedHosts
            ).onSuccess { ids += it }.onFailure(::notifyEnqueueError)
        }
        if (ids.isNotEmpty()) {
            onDownloadStarted(
                platform,
                DownloadSource.System(ids),
                spec,
                buildDownloadPreview(current, DownloadFormat.IMAGE, urls.first()),
                technical
            )
        }
    }

    fun enqueueAudio(destination: SaveDestination = SaveDestination.PRIVATE_VAULT) {
        val current = media ?: return
        if (destination == SaveDestination.PRIVATE_VAULT) {
            QuickEnqueueUseCase(context).enqueueAudioPrivate(
                platformName = platform.name,
                media = current,
                onDownloadStarted = onDownloadStarted,
                onError = { error -> Handler(Looper.getMainLooper()).post { Toast.makeText(context, error, Toast.LENGTH_LONG).show() } }
            )
            return
        }
        val mp3Url = current.mp3Url ?: return
        ensureNotifications()
        val allowedHosts = AllowedHosts.forPlatform(platform)
        val spec = DownloadLabelSpec.Audio
        val technical = spec.technicalLabel()
        val description = context.getString(
            R.string.download_description_audio,
            current.audioExtension.ifBlank { "mp3" }.uppercase(),
            platform.displayName
        )
        DownloadLauncher.enqueue(
            context,
            mp3Url,
            mediaFileName(platform, DownloadFormat.AUDIO, current.audioExtension, System.currentTimeMillis()),
            description,
            allowedHosts
        ).onSuccess { id ->
            onDownloadStarted(
                platform,
                DownloadSource.System(listOf(id)),
                spec,
                buildDownloadPreview(current, DownloadFormat.AUDIO),
                technical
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
                        text = stringResource(R.string.home_tagline),
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(onClick = { showPrivacy = true }) {
                    Icon(
                        Icons.Rounded.PrivacyTip,
                        contentDescription = stringResource(R.string.home_privacy_description),
                        tint = colors.textPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(R.string.home_headline),
                color = colors.textPrimary,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = stringResource(R.string.home_subline),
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
                placeholder = stringResource(R.string.home_link_placeholder, platform.displayName),
                label = stringResource(R.string.home_link_label, platform.displayName),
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
                    Text(
                        stringResource(R.string.home_paste),
                        color = colors.textPrimary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                PrimaryActionButton(
                    text = stringResource(R.string.home_preview),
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
                    onDownloadImages = ::enqueueImages,
                    modifier = Modifier.testTag("home_preview_ready")
                )
            } else {
                EmptyState(
                    title = stringResource(R.string.home_empty_title),
                    subtitle = stringResource(
                        R.string.home_empty_subtitle,
                        platform.displayName
                    )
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

/** Enlace que espera la autorización para probar yt-dlp. */
private data class PendingFallback(
    val link: String,
    val target: Platform
)

@Composable
internal fun LoadingOverlay(visible: Boolean, accent: Color) {
    val colors = LocalAppColors.current
    if (visible) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.background.copy(alpha = 0.82f))
                .testTag("home_loading_overlay")
                .semantics { liveRegion = LiveRegionMode.Polite },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = accent)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.home_searching),
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
