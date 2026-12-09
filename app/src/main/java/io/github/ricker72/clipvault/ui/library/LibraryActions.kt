package io.github.ricker72.clipvault.ui.library

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import io.github.ricker72.clipvault.data.DownloadFormat
import io.github.ricker72.clipvault.data.DownloadRecord
import io.github.ricker72.clipvault.data.mimeTypeFor
import java.io.File

/**
 * Devuelve una URI compartible (`content://`) para un registro de la biblioteca.
 *
 * Si `raw` ya es una `content://` se reutiliza. Si es un `file://` o una ruta
 * local, se expone a través de FileProvider; si la ruta queda fuera de las
 * raíces configuradas, se copia a caché y se comparte esa copia, evitando
 * `FileUriExposedException` en Android 7+.
 */
internal fun shareableLibraryUri(context: Context, raw: String?): Uri? {
    if (raw.isNullOrBlank()) return null
    val uri = Uri.parse(raw)
    if (uri.scheme == "content") return uri

    val file = File(uri.path ?: raw)
    if (!file.isFile) return null

    return runCatching {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrElse {
        val dir = File(context.cacheDir, "library_share").apply { mkdirs() }
        val copy = File(dir, file.name)
        file.copyTo(copy, overwrite = true)
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", copy)
    }
}

/** Comparte un registro de la biblioteca concediendo lectura temporal al destino. */
internal fun shareLibraryRecord(context: Context, record: DownloadRecord, title: String) {
    val uri = shareableLibraryUri(context, record.lastSnapshot?.localUri) ?: return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeTypeFor(record.lastSnapshot?.fileName ?: record.label)
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

private fun DownloadFormat.mimeType(): String = when (this) {
    DownloadFormat.VIDEO -> "video/*"
    DownloadFormat.IMAGE -> "image/*"
    DownloadFormat.AUDIO -> "audio/*"
}
