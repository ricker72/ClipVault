package io.github.ricker72.clipvault.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.ui.AppLogo
import io.github.ricker72.clipvault.ui.theme.LocalAppColors

/** Estado vacio comun: logo, mensaje y tres ventajas. */
@Composable
internal fun EmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppLogo(size = 88.dp)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            color = colors.textPrimary,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FeatureItem(
                icon = Icons.Rounded.VisibilityOff,
                label = stringResource(R.string.home_feature_watermark),
                color = colors.primary,
                modifier = Modifier.weight(1f)
            )
            FeatureItem(
                icon = Icons.Rounded.FlashOn,
                label = stringResource(R.string.home_feature_fast),
                color = colors.accent,
                modifier = Modifier.weight(1f)
            )
            FeatureItem(
                icon = Icons.Rounded.PlayCircleFilled,
                label = stringResource(R.string.home_feature_quality),
                color = colors.success,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun FeatureItem(icon: ImageVector, label: String, color: Color, modifier: Modifier = Modifier) {
    val colors = LocalAppColors.current
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(MaterialTheme.shapes.small)
                .background(color.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = label,
            color = colors.textSecondary,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 3
        )
    }
}
