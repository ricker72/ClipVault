package com.tiktokdownloader.app.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tiktokdownloader.app.data.Platform
import com.tiktokdownloader.app.ui.theme.FacebookBlue
import com.tiktokdownloader.app.ui.theme.TikTokBlack
import com.tiktokdownloader.app.ui.theme.TikTokCyan
import com.tiktokdownloader.app.ui.theme.TikTokLightGray
import com.tiktokdownloader.app.ui.theme.TikTokPink
import com.tiktokdownloader.app.ui.theme.TikTokPurple
import com.tiktokdownloader.app.ui.theme.TikTokSurface
import com.tiktokdownloader.app.ui.theme.TikTokWhite
import com.tiktokdownloader.app.ui.theme.YouTubeRed

private data class PlatformOption(
    val platform: Platform,
    val icon: ImageVector,
    val color: Color,
    val description: String
)

/** Selector que aparece justo despues de la intro animada. */
@Composable
fun PlatformSelectorScreen(
    autoDetect: Boolean = true,
    onSelected: (Platform) -> Unit,
    onAutoDetected: (Platform, String) -> Unit = { _, _ -> }
) {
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

    val options = listOf(
        PlatformOption(
            Platform.TIKTOK,
            Icons.Rounded.MusicNote,
            TikTokPink,
            "Videos, fotos HD y MP3 sin marca de agua"
        ),
        PlatformOption(
            Platform.YOUTUBE,
            Icons.Rounded.PlayCircleFilled,
            YouTubeRed,
            "Videos MP4 y audio MP3"
        ),
        PlatformOption(
            Platform.FACEBOOK,
            Icons.Rounded.Public,
            FacebookBlue,
            "Videos públicos en HD"
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TikTokBlack)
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
                        text = "Tiktok Downloader",
                        color = TikTokWhite,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Videos · Imágenes · MP3",
                        color = TikTokLightGray,
                        fontSize = 12.sp
                    )
                }
                IconButton(onClick = { showPrivacy = true }) {
                    Icon(
                        Icons.Rounded.PrivacyTip,
                        contentDescription = "Política de privacidad",
                        tint = TikTokWhite
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = "¿Qué quieres descargar?",
                color = TikTokWhite,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Elige una plataforma para continuar.",
                color = TikTokLightGray,
                fontSize = 14.sp,
                modifier = Modifier.padding(top = 6.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            options.forEachIndexed { index, option ->
                Card(
                    onClick = { onSelected(option.platform) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = TikTokSurface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .background(
                                    Brush.linearGradient(listOf(option.color, TikTokPurple)),
                                    RoundedCornerShape(14.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                option.icon,
                                contentDescription = null,
                                tint = TikTokWhite,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.platform.displayName,
                                color = TikTokWhite,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = option.description,
                                color = TikTokLightGray,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = option.color
                        )
                    }
                }
                if (index < options.lastIndex) Spacer(modifier = Modifier.height(14.dp))
            }

            Spacer(modifier = Modifier.height(28.dp))
        }

        if (showPrivacy) {
            PrivacyDialog(onDismiss = { showPrivacy = false })
        }
    }
}
