package io.github.ricker72.clipvault.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.ricker72.clipvault.ui.theme.LocalAppColors

internal const val FALLBACK_CONSENT_MESSAGE =
    "El primer método ha fallado, pero existe el Método Propio de la aplicación. ¿Autorizas a usarlo?"

/**
 * Autorización explícita antes de usar el método propio. La decisión de
 * recordar sólo se guarda si el usuario la marca; por defecto se pregunta
 * siempre.
 */
@Composable
internal fun FallbackConsentDialog(
    onAllow: (rememberDecision: Boolean) -> Unit,
    onDeny: (rememberDecision: Boolean) -> Unit,
    onDismiss: () -> Unit = {}
) {
    val colors = LocalAppColors.current
    var remember by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("fallback_dialog"),
        title = { Text("Método propio disponible") },
        text = {
            Column {
                Text(
                    text = FALLBACK_CONSENT_MESSAGE,
                    color = colors.textPrimary,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .toggleable(
                            value = remember,
                            role = Role.Checkbox,
                            onValueChange = { remember = it }
                        )
                        .testTag("fallback_remember"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(checked = remember, onCheckedChange = null)
                    Text(
                        text = "Recordar mi decisión",
                        color = colors.textSecondary,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAllow(remember) },
                modifier = Modifier.testTag("fallback_allow")
            ) {
                Text("Usar método propio")
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onDeny(remember) },
                modifier = Modifier.testTag("fallback_deny")
            ) {
                Text("No, gracias")
            }
        }
    )
}
