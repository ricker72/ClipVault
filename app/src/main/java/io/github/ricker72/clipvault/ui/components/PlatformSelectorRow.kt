package io.github.ricker72.clipvault.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.ui.theme.LocalAppColors

/**
 * Selector compacto de plataforma. La marca solo tiñe el acento; el resto
 * usa la superficie y el texto del sistema de diseno.
 */
@Composable
internal fun PlatformSelectorRow(
    selected: Platform,
    onSelect: (Platform) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Platform.entries.forEach { platform ->
            val isSelected = platform == selected
            val brand = platform.brandColor
            val shape = MaterialTheme.shapes.medium
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .background(
                        if (isSelected) brand.copy(alpha = 0.14f) else colors.surfaceElevated
                    )
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) brand else colors.outline,
                        shape = shape
                    )
                    .selectable(
                        selected = isSelected,
                        onClick = { onSelect(platform) },
                        role = Role.RadioButton
                    )
                    .testTag("platform_${platform.name}")
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(brand.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = platform.brandIcon,
                        contentDescription = null,
                        tint = brand,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = platform.displayName,
                    color = if (isSelected) colors.textPrimary else colors.textSecondary,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}
