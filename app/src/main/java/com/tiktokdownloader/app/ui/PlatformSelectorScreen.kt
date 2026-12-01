package com.tiktokdownloader.app.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import com.tiktokdownloader.app.data.Platform
import com.tiktokdownloader.app.ui.components.AppCard
import com.tiktokdownloader.app.ui.components.brandColor
import com.tiktokdownloader.app.ui.components.brandIcon
import com.tiktokdownloader.app.ui.components.tagline
import com.tiktokdownloader.app.ui.theme.LocalAppColors

/** Selector que aparece justo despues de la intro animada. */
@Composable
fun PlatformSelectorScreen(
    autoDetect: Boolean = true,
    onSelected: (Platform) -> Unit,
    onAutoDetected: (Platform, String) -> Unit = { _, _ -> }
) {
    val colors = LocalAppColors.current
    var showPrivacy by remember { mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current

    // Auto-deteccion desde el portapapeles al entrar al selector. Solo una vez
    // por sesion: al volver desde el Hub no se vuelve a leer el portapapeles.
    androidx.compose.runtime.LaunchedEffect(autoDetect) {
        if (!autoDetect) return@LaunchedEffect
        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE)
            as? android.content.ClipboardManager
        val clipText = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
        if (!clipText.isNullOrBlank()) {
            val detected = com.tiktokdownloader.app.data.detectPlatform(clipText)
            val url = com.tiktokdownloader.app.data.extractSingleUrl(clipText)
            if (detected != null && url != null) {
                onAutoDetected(detected, url)
                return@LaunchedEffect
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AppLogo(size = 52.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TikTok Downloader",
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

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "¿Qué quieres descargar?",
                color = colors.textPrimary,
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Elige una plataforma para continuar.",
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 6.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Platform.entries.forEach { platform ->
                AppCard(
                    onClick = { onSelected(platform) },
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(MaterialTheme.shapes.medium)
                                .background(
                                    Brush.linearGradient(
                                        listOf(platform.brandColor, colors.primary)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = platform.brandIcon,
                                contentDescription = null,
                                tint = colors.textPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = platform.displayName,
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = platform.tagline,
                                color = colors.textSecondary,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = platform.brandColor
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            Spacer(modifier = Modifier.height(14.dp))
        }

        if (showPrivacy) {
            PrivacyDialog(onDismiss = { showPrivacy = false })
        }
    }
}
