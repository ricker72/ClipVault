package io.github.ricker72.clipvault.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.clickable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.window.Dialog
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.ui.theme.LocalAppColors

/**
 * Diálogo de consentimiento para usar yt-dlp como respaldo cuando el método
 * propio de la app falla.
 *
 * [onAllow] se invoca cuando el usuario acepta usar yt-dlp.
 * [onDeny] se invoca cuando rechaza.
 * [onDismiss] se invoca cuando cierra el diálogo sin decidir.
 */
@Composable
internal fun FallbackConsentDialog(
    onAllow: (rememberDecision: Boolean) -> Unit,
    onDeny: (rememberDecision: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalAppColors.current
    var rememberDecision by remember { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp)
                .testTag("fallback_dialog"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.fallback_dialog_title),
                color = colors.textPrimary,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            Text(
                text = stringResource(R.string.fallback_dialog_message),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 20.dp)
            )
            androidx.compose.foundation.layout.Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .testTag("fallback_remember")
                    .clickable { rememberDecision = !rememberDecision }
            ) {
                Checkbox(
                    checked = rememberDecision,
                    onCheckedChange = { rememberDecision = it }
                )
                Text(stringResource(R.string.fallback_remember_decision))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween
            ) {
                TextButton(onClick = { onDismiss() }) {
                    Text(stringResource(R.string.action_cancel))
                }
                TextButton(onClick = { onDeny(rememberDecision) }) {
                    Text(stringResource(R.string.fallback_deny))
                }
                TextButton(
                    onClick = { onAllow(rememberDecision) },
                    modifier = Modifier.testTag("fallback_allow")
                ) {
                    Text(stringResource(R.string.fallback_allow))
                }
            }
        }
    }
}
