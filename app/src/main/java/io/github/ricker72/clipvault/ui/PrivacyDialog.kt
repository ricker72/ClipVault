package io.github.ricker72.clipvault.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

private const val PRIVACY_TEXT = """ClipVault no requiere cuenta ni inicio de sesión.

No recopila datos personales, no tiene analytics ni publicidad y no guarda historial de enlaces.

Qué procesa:
• El enlace que pegas (TikTok, YouTube o Facebook) se envía a los sitios públicos necesarios para resolver el archivo; la app no lo almacena.
• Para YouTube, la app consulta directamente el reproductor público desde Kotlin; no usa vista web, cookies, claves de API ni tokens.
• En TikTok y Facebook, si el método principal falla, la app pide autorización antes de leer la página pública del contenido. Puedes cambiar esa preferencia en Ajustes › Descargas; el método propio no inicia sesión ni evita verificaciones.
• El archivo que descargas se guarda solo en Descargas/clipvault/ de tu dispositivo.
• Las notificaciones las gestiona el sistema Android.

La app no lee tu galería, no accede al micrófono, no lee contactos ni obtiene tu ubicación.

Permisos: INTERNET y ACCESS_NETWORK_STATE para descargar; POST_NOTIFICATIONS se solicita solo cuando inicias una descarga y puedes denegarlo.

Seguridad: todo el tráfico de la app es HTTPS, el texto claro está bloqueado, las redirecciones se validan, el backup está desactivado y no se escriben logs con enlaces.

Tus datos: como no se recopilan, no hay perfiles que revisar o eliminar. Borra los archivos descargados o desinstala la app cuando quieras.

La política completa está en PRIVACY_POLICY.md del repositorio."""

@Composable
fun PrivacyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Política de privacidad") },
        text = {
            Text(
                text = PRIVACY_TEXT,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Entendido") }
        }
    )
}
