package io.github.ricker72.clipvault.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.ricker72.clipvault.ui.IconPack
import io.github.ricker72.clipvault.ui.theme.LocalAppColors

/** Logo reutilizable: capa de acento desplazada + capa principal con flecha. */
@Composable
fun AppLogo(
    modifier: Modifier = Modifier,
    size: Dp = 96.dp,
    contentDescription: String? = null
) {
    val colors = LocalAppColors.current
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = 7.dp, y = 7.dp)
                .clip(RoundedCornerShape(size * 0.3f))
                .background(colors.accent.copy(alpha = 0.45f))
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(x = (-7).dp, y = (-7).dp)
                .clip(RoundedCornerShape(size * 0.3f))
                .background(
                    Brush.linearGradient(listOf(colors.primary, colors.primaryAction))
                ),
            contentAlignment = Alignment.Center
        ) {
            val icon: Painter = painterResource(id = IconPack.download)
            Icon(
                painter = icon,
                contentDescription = contentDescription,
                tint = colors.textPrimary,
                modifier = Modifier.size(size * 0.48f)
            )
        }
    }
}
