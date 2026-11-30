package com.tiktokdownloader.app.ui

import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.webkit.WebSettings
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.tiktokdownloader.app.data.AllowedHosts
import com.tiktokdownloader.app.data.DownloadFormat
import com.tiktokdownloader.app.data.DownloadLauncher
import com.tiktokdownloader.app.data.DownloadMedia
import com.tiktokdownloader.app.data.DownloadPreview
import com.tiktokdownloader.app.data.FacebookResolver
import com.tiktokdownloader.app.data.Platform
import com.tiktokdownloader.app.data.VerificationRequiredException
import com.tiktokdownloader.app.data.YouTubeResolver
import com.tiktokdownloader.app.data.buildDownloadPreview
import com.tiktokdownloader.app.data.extractUrl
import com.tiktokdownloader.app.data.mediaFileName
import com.tiktokdownloader.app.data.platformUserAgent
import com.tiktokdownloader.app.data.resolver
import com.tiktokdownloader.app.ui.theme.FacebookBlue
import com.tiktokdownloader.app.ui.theme.TikTokBlack
import com.tiktokdownloader.app.ui.theme.TikTokCyan
import com.tiktokdownloader.app.ui.theme.TikTokGray
import com.tiktokdownloader.app.ui.theme.TikTokLightGray
import com.tiktokdownloader.app.ui.theme.TikTokPink
import com.tiktokdownloader.app.ui.theme.TikTokPurple
import com.tiktokdownloader.app.ui.theme.TikTokSurface
import com.tiktokdownloader.app.ui.theme.TikTokWhite
import com.tiktokdownloader.app.ui.theme.YouTubeRed
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DownloadHubScreen(
    platform: Platform,
    youtubeBridge: WebViewSignedRequestBridge,
    onBack: () -> Unit,
    onDownloadStarted: (Platform, List<Long>, String, DownloadPreview) -> Unit,
    onRequestNotifications: () -> Unit = {},
    enableSigningHost: Boolean = true
) {
    var url by remember(platform) { mutableStateOf("") }
    var isResolving by remember(platform) { mutableStateOf(false) }
    var media by remember(platform) { mutableStateOf<DownloadMedia?>(null) }
    var showPreviewDialog by remember(platform) { mutableStateOf(false) }
    var showPrivacy by remember { mutableStateOf(false) }
    var verificationRequired by remember(platform) { mutableStateOf(false) }
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scope = rememberCoroutineScope()

    val accent = when (platform) {
        Platform.TIKTOK -> TikTokPink
        Platform.YOUTUBE -> YouTubeRed
        Platform.FACEBOOK -> FacebookBlue
    }
    val subtitle = when (platform) {
        Platform.TIKTOK -> "Videos · Imágenes · MP3"
        Platform.YOUTUBE -> "Videos · MP4 · MP3"
        Platform.FACEBOOK -> "Videos · HD · MP4"
    }
    val webViewUserAgent = remember { WebSettings.getDefaultUserAgent(context) }
    val resolver = remember(platform, youtubeBridge, webViewUserAgent) {
        platform.resolver(
            youtube = YouTubeResolver(youtubeBridge),
            facebook = FacebookResolver(platformUserAgent(Platform.FACEBOOK, webViewUserAgent))
        )
    }
    val allowedHosts = remember(platform) { AllowedHosts.forPlatform(platform) }
    val notificationRequested = remember(platform) { mutableStateOf(false) }

    fun ensureNotifications() {
        if (!notificationRequested.value) {
            notificationRequested.value = true
            onRequestNotifications()
        }
    }

    BackHandler(onBack = onBack)

    fun resolveMedia(raw: String) {
        val link = platform.extractUrl(raw)
        if (link == null) {
            Toast.makeText(context, "Pega un enlace de ${platform.displayName} válido", Toast.LENGTH_SHORT).show()
            return
        }
        keyboardController?.hide()
        isResolving = true
        scope.launch {
            try {
                val result = resolver.resolve(link)
                media = result
                if (!result.hasVideo && !result.hasImages) {
                    Toast.makeText(context, "No se encontraron medios en ese enlace", Toast.LENGTH_LONG).show()
                }
            } catch (e: VerificationRequiredException) {
                media = null
                if (platform == Platform.YOUTUBE) verificationRequired = true
                else Toast.makeText(context, e.message ?: "Error al procesar el enlace", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                media = null
                Toast.makeText(context, e.message ?: "Error al procesar el enlace", Toast.LENGTH_LONG).show()
            } finally {
                isResolving = false
            }
        }
    }

    fun notifyEnqueueError(error: Throwable) {
        Toast.makeText(
            context,
            error.message ?: "No se pudo iniciar la descarga",
            Toast.LENGTH_LONG
        ).show()
    }

    fun enqueueVideo() {
        val current = media ?: return
        val videoUrl = current.videoUrl ?: return
        ensureNotifications()
        val fileName = mediaFileName(platform, DownloadFormat.VIDEO, "mp4", System.currentTimeMillis())
        DownloadLauncher.enqueue(
            context, videoUrl, fileName, "Video HD de ${platform.displayName}", allowedHosts
        ).onSuccess { id ->
            onDownloadStarted(
                platform,
                listOf(id),
                "Video MP4",
                buildDownloadPreview(current, DownloadFormat.VIDEO)
            )
        }.onFailure(::notifyEnqueueError)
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
                ids,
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
            mediaFileName(platform, DownloadFormat.AUDIO, "mp3", System.currentTimeMillis()),
            "Audio MP3 de ${platform.displayName}",
            allowedHosts
        ).onSuccess { id ->
            onDownloadStarted(
                platform,
                listOf(id),
                "Audio MP3",
                buildDownloadPreview(current, DownloadFormat.AUDIO)
            )
        }.onFailure(::notifyEnqueueError)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(TikTokBlack)
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Brush.horizontalGradient(listOf(accent, TikTokPurple, TikTokCyan)))
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Cambiar plataforma",
                        tint = TikTokWhite
                    )
                }
                Spacer(modifier = Modifier.width(44.dp))
                Column {
                    Text(
                        text = "Tiktok Downloader",
                        color = TikTokWhite,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$subtitle · ${platform.displayName}",
                        color = TikTokWhite.copy(alpha = 0.85f),
                        fontSize = 11.sp
                    )
                }
                IconButton(
                    onClick = { showPrivacy = true },
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Icon(
                        Icons.Rounded.PrivacyTip,
                        contentDescription = "Política de privacidad",
                        tint = TikTokWhite
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = when (platform) {
                        Platform.TIKTOK -> "Descarga sin marca de agua"
                        Platform.YOUTUBE -> "Descarga videos y MP3 de YouTube"
                        Platform.FACEBOOK -> "Descarga videos de Facebook"
                    },
                    color = TikTokWhite,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Pega un enlace, mira la vista previa y elige el formato.",
                    color = TikTokLightGray,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp)),
                    placeholder = {
                        Text("Pega el enlace de ${platform.displayName} aquí...", color = TikTokLightGray)
                    },
                    label = { Text("Enlace de ${platform.displayName}", color = TikTokLightGray) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Download, contentDescription = null, tint = accent)
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = TikTokGray,
                        focusedContainerColor = TikTokSurface,
                        unfocusedContainerColor = TikTokSurface,
                        cursorColor = accent,
                        focusedTextColor = TikTokWhite,
                        unfocusedTextColor = TikTokWhite
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = { keyboardController?.hide(); resolveMedia(url) }
                    ),
                    trailingIcon = {
                        if (url.isNotEmpty()) {
                            IconButton(onClick = {
                                url = ""
                                media = null
                            }) {
                                Icon(
                                    Icons.Rounded.Clear,
                                    contentDescription = "Limpiar",
                                    tint = TikTokLightGray
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(16.dp)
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
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        enabled = !isResolving,
                        colors = ButtonDefaults.buttonColors(containerColor = TikTokGray)
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = TikTokWhite)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pegar", color = TikTokWhite, fontWeight = FontWeight.Medium)
                    }

                    OutlinedButton(
                        onClick = { resolveMedia(url) },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(14.dp),
                        enabled = !isResolving
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = accent)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Vista previa", color = TikTokWhite, fontWeight = FontWeight.Medium)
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

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Descargar como",
                        color = TikTokWhite,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    FormatButton(
                        icon = Icons.Rounded.Download,
                        label = "Video MP4",
                        detail = "Mejor calidad disponible",
                        color = accent,
                        enabled = current.hasVideo,
                        onClick = ::enqueueVideo
                    )

                    if (platform == Platform.TIKTOK) {
                        Spacer(modifier = Modifier.height(10.dp))

                        FormatButton(
                            icon = Icons.Rounded.Image,
                            label = "Imágenes",
                            detail = "${current.imageUrls.size} disponible(s)",
                            color = TikTokCyan,
                            enabled = current.hasImages,
                            onClick = ::enqueueImages
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    FormatButton(
                        icon = Icons.Rounded.Audiotrack,
                        label = "Audio MP3",
                        detail = "Extrae el audio",
                        color = TikTokPurple,
                        enabled = current.hasAudio,
                        onClick = ::enqueueAudio
                    )
                } else {
                    EmptyState(accent = accent)
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        }

        LoadingOverlay(visible = isResolving, accent = accent)

        val previewUrl = media?.previewUrl
        if (showPreviewDialog && previewUrl != null) {
            Dialog(
                onDismissRequest = { showPreviewDialog = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = TikTokSurface)
                ) {
                    Box {
                        AndroidView(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(320.dp),
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    setVideoURI(Uri.parse(previewUrl))
                                    setOnPreparedListener { player ->
                                        player.isLooping = true
                                        player.setVolume(0f, 0f)
                                        player.start()
                                    }
                                }
                            }
                        )
                        IconButton(
                            onClick = { showPreviewDialog = false },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                        ) {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Cerrar vista previa",
                                tint = TikTokWhite
                            )
                        }
                    }
                }
            }
        }

        if (showPrivacy) {
            PrivacyDialog(onDismiss = { showPrivacy = false })
        }

        if (verificationRequired && platform == Platform.YOUTUBE) {
            Dialog(
                onDismissRequest = { verificationRequired = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = TikTokSurface)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "Verificación del sitio",
                            color = TikTokWhite,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Completa la verificación en la ventana. La app no la omite ni la resuelve por ti; la operación está en pausa.",
                            color = TikTokLightGray,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        YouTubeVerificationWebView()
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { verificationRequired = false },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancelar", color = TikTokWhite)
                            }
                            Button(
                                onClick = {
                                    verificationRequired = false
                                    youtubeBridge.reloadForVerification()
                                    resolveMedia(url)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Reintentar", color = TikTokWhite)
                            }
                        }
                    }
                }
            }
        }

        if (platform == Platform.YOUTUBE) {
            YouTubeSessionHost(bridge = youtubeBridge, enableSessionHost = enableSigningHost)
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = TikTokSurface)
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
                        .background(Brush.linearGradient(listOf(accent, TikTokPurple, TikTokCyan)))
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
                    tint = TikTokWhite,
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
                        color = TikTokCyan,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = media.title ?: "Video de ${platform.displayName}",
                    color = TikTokWhite,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                media.duration?.let {
                    Text(text = it, color = TikTokLightGray, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun FormatButton(
    icon: ImageVector,
    label: String,
    detail: String,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = TikTokSurface,
            disabledContainerColor = TikTokSurface
        )
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(color.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                color = if (enabled) TikTokWhite else TikTokLightGray,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
            Text(text = detail, color = TikTokLightGray, fontSize = 11.sp)
        }
        Icon(
            Icons.Rounded.Download,
            contentDescription = null,
            tint = if (enabled) color else TikTokGray
        )
    }
}

@Composable
private fun EmptyState(accent: Color) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppLogo(size = 88.dp)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Pega un enlace para ver la vista previa",
            color = TikTokLightGray,
            fontSize = 15.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            FeatureItem(Icons.Rounded.VisibilityOff, "Sin marca de agua", accent)
            FeatureItem(Icons.Rounded.FlashOn, "Súper rápido", TikTokCyan)
            FeatureItem(Icons.Rounded.PlayCircleFilled, "HD y MP3", TikTokPurple)
        }
    }
}

@Composable
private fun FeatureItem(icon: ImageVector, label: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            color = TikTokLightGray,
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun LoadingOverlay(visible: Boolean, accent: Color) {
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator(color = accent)
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Buscando el video...",
                    color = TikTokWhite,
                    fontSize = 14.sp
                )
            }
        }
    }
}
