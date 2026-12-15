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
import androidx.compose.material3.Button
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.annotation.StringRes
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.AppSettings
import io.github.ricker72.clipvault.data.AppLanguage
import io.github.ricker72.clipvault.data.ExternalFallbackPolicy
import io.github.ricker72.clipvault.data.ThemeMode
import io.github.ricker72.clipvault.data.effectiveAppLanguage
import io.github.ricker72.clipvault.ui.PrivacyDialog
import io.github.ricker72.clipvault.ui.components.AppCard
import io.github.ricker72.clipvault.ui.components.SectionHeader
import io.github.ricker72.clipvault.ui.localizedLanguageName
import io.github.ricker72.clipvault.ui.theme.LocalAppColors

/** Pantalla de preferencias. El estado lo posee `AppNavigation`, no el repositorio. */
@Composable
internal fun SettingsScreen(
    settings: AppSettings,
    systemDark: Boolean,
    versionName: String,
    onLanguageChange: (AppLanguage) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAmoledChange: (Boolean) -> Unit,
    onExternalFallbackChange: (ExternalFallbackPolicy) -> Unit,
    onAutoCompressChange: (Boolean) -> Unit,
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val detectedLanguage = remember(context, settings.language) {
        context.effectiveAppLanguage(settings.language)
    }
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
            text = stringResource(R.string.settings_title),
            color = colors.textPrimary,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            text = stringResource(R.string.settings_subtitle),
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
        )

        SectionHeader(
            title = stringResource(R.string.settings_language_title),
            subtitle = stringResource(R.string.settings_language_subtitle)
        )
        Spacer(modifier = Modifier.height(12.dp))
        AppCard(contentPadding = PaddingValues(vertical = 8.dp)) {
            Column(modifier = Modifier.selectableGroup()) {
                AppLanguage.entries.forEach { language ->
                    LanguageOptionRow(
                        language = language,
                        selected = settings.language == language,
                        systemSubtitle = stringResource(
                            R.string.settings_language_detected,
                            localizedLanguageName(detectedLanguage)
                        ),
                        onClick = { onLanguageChange(language) }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        SectionHeader(
            title = stringResource(R.string.settings_appearance_title),
            subtitle = stringResource(R.string.settings_appearance_subtitle)
        )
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
            title = stringResource(R.string.settings_downloads_title),
            subtitle = stringResource(R.string.settings_downloads_subtitle)
        )
        Spacer(modifier = Modifier.height(12.dp))
        AppCard(contentPadding = PaddingValues(vertical = 8.dp)) {
            Column(modifier = Modifier.selectableGroup()) {
                AutoCompressRow(
                    checked = settings.shareSheetAutoCompressDefault,
                    enabled = false,
                    onCheckedChange = onAutoCompressChange
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        SectionHeader(title = stringResource(R.string.settings_privacy_title))
        Spacer(modifier = Modifier.height(12.dp))
        AppCard(modifier = Modifier.testTag("settings_privacy"), onClick = { showPrivacy = true }) {
            Text(
                text = stringResource(R.string.settings_privacy_label),
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = stringResource(R.string.settings_privacy_description),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 2.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        SectionHeader(title = "Vault backup", subtitle = "Encrypted export and import")
        Spacer(modifier = Modifier.height(12.dp))
        AppCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onExportBackup) { Text("Export") }
                Button(onClick = onImportBackup) { Text("Import") }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        SectionHeader(title = stringResource(R.string.settings_about_title))
        Spacer(modifier = Modifier.height(12.dp))
        AppCard {
            Text(
                text = stringResource(R.string.app_name),
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = stringResource(R.string.settings_version, versionName),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                text = stringResource(R.string.settings_about_description),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 12.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = stringResource(R.string.settings_footer),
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
private fun LanguageOptionRow(
    language: AppLanguage,
    selected: Boolean,
    systemSubtitle: String,
    onClick: () -> Unit
) {
    val colors = LocalAppColors.current
    val title = language.nativeName ?: stringResource(R.string.settings_language_system)
    val description = when (language) {
        AppLanguage.SYSTEM -> systemSubtitle
        AppLanguage.SPANISH -> stringResource(R.string.language_spanish)
        AppLanguage.ENGLISH -> stringResource(R.string.language_english)
        AppLanguage.PORTUGUESE -> stringResource(R.string.language_portuguese)
        AppLanguage.RUSSIAN -> stringResource(R.string.language_russian)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("language_${language.name}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = language.flag,
            color = colors.textPrimary,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(end = 10.dp)
        )
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.padding(start = 8.dp)) {
            Text(
                text = title,
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = description,
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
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
                text = stringResource(R.string.settings_amoled),
                color = if (enabled) colors.textPrimary else colors.textSecondary,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = stringResource(R.string.settings_amoled_description),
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
private fun ThemeMode.label(): String = stringResource(labelRes())

@Composable
private fun FallbackPolicyRow(
    policy: ExternalFallbackPolicy,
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
        androidx.compose.material3.RadioButton(selected = selected, onClick = null)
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

@Composable
private fun ExternalFallbackPolicy.label(): String = stringResource(labelRes())

@Composable
private fun ExternalFallbackPolicy.description(): String = stringResource(descriptionRes())

@StringRes
private fun ExternalFallbackPolicy.labelRes(): Int = when (this) {
    ExternalFallbackPolicy.ASK -> R.string.fallback_policy_ask
    ExternalFallbackPolicy.ALLOW -> R.string.fallback_policy_allow
    ExternalFallbackPolicy.DENY -> R.string.fallback_policy_deny
}

@StringRes
private fun ExternalFallbackPolicy.descriptionRes(): Int = when (this) {
    ExternalFallbackPolicy.ASK -> R.string.fallback_policy_ask_description
    ExternalFallbackPolicy.ALLOW -> R.string.fallback_policy_allow_description
    ExternalFallbackPolicy.DENY -> R.string.fallback_policy_deny_description
}

@Composable
private fun ThemeMode.description(): String = stringResource(descriptionRes())

@StringRes
private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

@StringRes
private fun ThemeMode.descriptionRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.theme_system_description
    ThemeMode.LIGHT -> R.string.theme_light_description
    ThemeMode.DARK -> R.string.theme_dark_description
}

@Composable
private fun AutoCompressRow(
    checked: Boolean,
    enabled: Boolean = true,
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
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("share_auto_compress_switch"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = stringResource(R.string.pref_share_auto_compress_title),
                color = if (enabled) colors.textPrimary else colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = stringResource(if (enabled) R.string.pref_share_auto_compress_summary else R.string.pref_share_auto_compress_unavailable),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = if (enabled) onCheckedChange else null,
            enabled = enabled
        )
    }
}
