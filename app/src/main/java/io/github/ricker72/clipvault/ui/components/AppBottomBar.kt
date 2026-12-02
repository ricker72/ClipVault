package io.github.ricker72.clipvault.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import io.github.ricker72.clipvault.AppTab
import io.github.ricker72.clipvault.ui.theme.LocalAppColors

/** Navegacion principal: Inicio, Descargas y Ajustes. */
@Composable
internal fun AppBottomBar(
    selected: AppTab,
    onSelect: (AppTab) -> Unit
) {
    val colors = LocalAppColors.current
    NavigationBar(containerColor = colors.surface) {
        BottomItem(AppTab.HOME, "Inicio", Icons.Rounded.Home, selected, onSelect)
        BottomItem(AppTab.DOWNLOADS, "Descargas", Icons.Rounded.Download, selected, onSelect)
        BottomItem(AppTab.SETTINGS, "Ajustes", Icons.Rounded.Settings, selected, onSelect)
    }
}

@Composable
private fun RowScope.BottomItem(
    tab: AppTab,
    label: String,
    icon: ImageVector,
    selected: AppTab,
    onSelect: (AppTab) -> Unit
) {
    val colors = LocalAppColors.current
    NavigationBarItem(
        selected = selected == tab,
        onClick = { onSelect(tab) },
        icon = { Icon(imageVector = icon, contentDescription = null) },
        label = { Text(label) },
        modifier = Modifier.testTag(tab.testTag),
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = colors.primaryAction,
            selectedTextColor = colors.primaryAction,
            indicatorColor = colors.primary.copy(alpha = 0.16f),
            unselectedIconColor = colors.textSecondary,
            unselectedTextColor = colors.textSecondary
        )
    )
}

private val AppTab.testTag: String
    get() = when (this) {
        AppTab.HOME -> "tab_inicio"
        AppTab.DOWNLOADS -> "tab_descargas"
        AppTab.SETTINGS -> "tab_ajustes"
    }
