package com.tiktokdownloader.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tiktokdownloader.app.ui.theme.TikTokCyan
import com.tiktokdownloader.app.ui.theme.TikTokPink

/** Logo reutilizable: capa cian desplazada + capa rosa con flecha de descarga. */
@Composable
fun AppLogo(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 7.dp, y = 7.dp)
                .clip(RoundedCornerShape(size * 0.3f))
                .background(TikTokCyan.copy(alpha = 0.55f))
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = (-7).dp, y = (-7).dp)
                .clip(RoundedCornerShape(size * 0.3f))
                .background(
                    Brush.linearGradient(listOf(TikTokPink, Color(0xFFFF0050)))
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = "Logo de Tiktok Downloader",
                tint = Color.White,
                modifier = Modifier.size(size * 0.48f)
            )
        }
    }
}
