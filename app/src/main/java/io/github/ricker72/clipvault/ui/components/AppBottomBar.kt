package io.github.ricker72.clipvault.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import io.github.ricker72.clipvault.AppTab
import io.github.ricker72.clipvault.ui.IconPack
import io.github.ricker72.clipvault.ui.theme.LocalAppColors

/** Navegacion principal: Inicio, Descargas y Ajustes. */
@Composable
internal fun AppBottomBar(
    selected: AppTab,
    onSelect: (AppTab) -> Unit
) {
    val colors = LocalAppColors.current
    NavigationBar(containerColor = colors.surface) {
        BottomItem(AppTab.HOME, "Inicio", painterResource(id = IconPack.home), selected, onSelect)
        BottomItem(AppTab.DOWNLOADS, "Descargas", painterResource(id = IconPack.download), selected, onSelect)
        BottomItem(AppTab.SETTINGS, "Ajustes", painterResource(id = IconPack.settings), selected, onSelect)
    }
}

@Composable
private fun RowScope.BottomItem(
    tab: AppTab,
    label: String,
    icon: Painter,
    selected: AppTab,
    onSelect: (AppTab) -> Unit
) {
    val colors = LocalAppColors.current
    NavigationBarItem(
        selected = selected == tab,
        onClick = { onSelect(tab) },
        icon = { Icon(painter = icon, contentDescription = null, modifier = Modifier.size(24.dp)) },
        label = { Text(label) },
        modifier = Modifier.testTag(tab.testTag),
        colors = NavigationBarItemDefaults.colors(
            selectedIconColor = Color.Unspecified,
            selectedTextColor = colors.primaryAction,
            indicatorColor = colors.primary.copy(alpha = 0.16f),
            unselectedIconColor = Color.Unspecified,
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
