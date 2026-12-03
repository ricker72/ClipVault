package io.github.ricker72.clipvault.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.AppSettings
import io.github.ricker72.clipvault.data.NativeFallbackPolicy
import io.github.ricker72.clipvault.data.ThemeMode
import io.github.ricker72.clipvault.ui.PrivacyDialog
import io.github.ricker72.clipvault.ui.components.AppCard
import io.github.ricker72.clipvault.ui.components.SectionHeader
import io.github.ricker72.clipvault.ui.theme.LocalAppColors

/** Pantalla de preferencias. El estado lo posee `AppNavigation`, no el repositorio. */
@Composable
internal fun SettingsScreen(
    settings: AppSettings,
    systemDark: Boolean,
    versionName: String,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAmoledChange: (Boolean) -> Unit,
    onNativeFallbackChange: (NativeFallbackPolicy) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    var showPrivacy by remember { mutableStateOf(false) }
    val effectiveDark = settings.themeMode.isDark(systemDark)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag("settings_screen")
    ) {
        Text(
            text = "Ajustes",
            color = colors.textPrimary,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            text = "Personaliza la apariencia y consulta la información de la app",
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
        )

        SectionHeader(title = "Apariencia", subtitle = "Se aplica al instante")
        Spacer(modifier = Modifier.height(12.dp))
        AppCard(contentPadding = PaddingValues(vertical = 8.dp)) {
            Column(modifier = Modifier.selectableGroup()) {
                ThemeMode.entries.forEach { mode ->
                    ThemeOptionRow(
                        mode = mode,
                        selected = settings.themeMode == mode,
                        onClick = { onThemeModeChange(mode) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        AppCard(contentPadding = PaddingValues(vertical = 8.dp)) {
            AmoledRow(
                checked = settings.amoled,
                enabled = effectiveDark,
                onCheckedChange = onAmoledChange
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        SectionHeader(
            title = "Descargas",
            subtitle = "Método propio para TikTok y Facebook"
        )
        Spacer(modifier = Modifier.height(12.dp))
        AppCard(contentPadding = PaddingValues(vertical = 8.dp)) {
            Column(modifier = Modifier.selectableGroup()) {
                NativeFallbackPolicy.entries.forEach { policy ->
                    FallbackPolicyRow(
                        policy = policy,
                        selected = settings.nativeFallback == policy,
                        onClick = { onNativeFallbackChange(policy) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        SectionHeader(title = "Privacidad")
        Spacer(modifier = Modifier.height(12.dp))
        AppCard(modifier = Modifier.testTag("settings_privacy"), onClick = { showPrivacy = true }) {
            Text(
                text = "Política de privacidad",
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = "Qué procesa la app y qué no guarda",
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        SectionHeader(title = "Acerca de")
        Spacer(modifier = Modifier.height(12.dp))
        AppCard {
            Text(
                text = stringResource(R.string.app_name),
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Versión $versionName",
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = "Descarga vídeos de TikTok, YouTube y Facebook sin marca de agua, " +
                    "sin cuentas y sin publicidad.",
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 12.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Hecho con cuidado para tu galería",
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
    }

    if (showPrivacy) {
        PrivacyDialog(onDismiss = { showPrivacy = false })
    }
}

@Composable
private fun ThemeOptionRow(
    mode: ThemeMode,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("theme_${mode.name}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.padding(start = 12.dp)) {
            Text(
                text = mode.label(),
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = mode.description(),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun AmoledRow(
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("amoled_switch"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.padding(end = 12.dp)) {
            Text(
                text = "Negro puro (AMOLED)",
                color = if (enabled) colors.textPrimary else colors.textSecondary,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = "Se aplica cuando el tema es oscuro",
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled
        )
    }
}

@Composable
private fun FallbackPolicyRow(
    policy: NativeFallbackPolicy,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("native_fallback_${policy.name}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.padding(start = 12.dp)) {
            Text(
                text = policy.label(),
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = policy.description(),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

private fun NativeFallbackPolicy.label(): String = when (this) {
    NativeFallbackPolicy.ASK -> "Preguntar siempre"
    NativeFallbackPolicy.ALLOW -> "Permitir automáticamente"
    NativeFallbackPolicy.DENY -> "No usar el método propio"
}

private fun NativeFallbackPolicy.description(): String = when (this) {
    NativeFallbackPolicy.ASK -> "Te pedirá autorización si el método principal falla"
    NativeFallbackPolicy.ALLOW -> "Prueba el método propio sin preguntar cuando falle el principal"
    NativeFallbackPolicy.DENY -> "Solo se intentará el método principal"
}

private fun ThemeMode.label(): String = when (this) {
    ThemeMode.SYSTEM -> "Sistema"
    ThemeMode.LIGHT -> "Claro"
    ThemeMode.DARK -> "Oscuro"
}

private fun ThemeMode.description(): String = when (this) {
    ThemeMode.SYSTEM -> "Sigue el ajuste del dispositivo"
    ThemeMode.LIGHT -> "Fondo claro y texto oscuro"
    ThemeMode.DARK -> "Fondo profundo y detalles violeta"
}
