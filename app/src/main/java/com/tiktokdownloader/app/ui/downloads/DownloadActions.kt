package com.tiktokdownloader.app.ui.downloads

import android.app.DownloadManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import android.widget.Toast
import com.tiktokdownloader.app.data.DOWNLOAD_NOT_FOUND
import com.tiktokdownloader.app.data.DownloadSnapshot
import com.tiktokdownloader.app.data.DownloadSource
import com.tiktokdownloader.app.data.HdDownloadRepository
import com.tiktokdownloader.app.data.mimeTypeFor

/**
 * Abre el archivo con una URI `content://`.
 *
 * Para descargas del sistema se pregunta al DownloadManager por su URI publica;
 * `COLUMN_LOCAL_URI` devuelve `file://` y lanzaba FileUriExposedException en
 * Android 7+.
 */
internal fun openDownloadedFile(
    context: Context,
    source: DownloadSource,
    localUri: String?,
    fileName: String
) {
    val uri = when (source) {
        is DownloadSource.System -> {
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            source.ids.firstOrNull()?.let(manager::getUriForDownloadedFile)
        }

        is DownloadSource.Hd -> localUri?.takeIf { it.isNotBlank() }?.let(Uri::parse)
    }
    if (uri == null) {
        Toast.makeText(context, "El archivo aún no está listo", Toast.LENGTH_SHORT).show()
        return
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mimeTypeFor(fileName))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        intent.clipData = ClipData.newRawUri("", uri)
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, "No hay app para abrir este archivo", Toast.LENGTH_SHORT).show()
    }
}

internal fun cancelDownload(context: Context, source: DownloadSource) {
    when (source) {
        is DownloadSource.System -> {
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            source.ids.forEach(manager::remove)
        }

        is DownloadSource.Hd -> HdDownloadRepository.cancel(source.jobId)
    }
}

internal fun readableSize(context: Context, bytes: Long): String =
    Formatter.formatFileSize(context, bytes)

internal fun querySnapshot(manager: DownloadManager, id: Long): DownloadSnapshot {
    val cursor = manager.query(DownloadManager.Query().setFilterById(id))
        ?: return DownloadSnapshot(status = DOWNLOAD_NOT_FOUND)
    return cursor.use { c ->
        if (!c.moveToFirst()) {
            DownloadSnapshot(status = DOWNLOAD_NOT_FOUND)
        } else {
            fun intValue(name: String): Int? {
                val index = c.getColumnIndex(name)
                return if (index >= 0) c.getInt(index) else null
            }

            fun longValue(name: String): Long? {
                val index = c.getColumnIndex(name)
                return if (index >= 0) c.getLong(index) else null
            }

            fun textValue(name: String): String? {
                val index = c.getColumnIndex(name)
                return if (index >= 0) c.getString(index) else null
            }

            val downloaded = longValue(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR) ?: 0L
            val total = longValue(DownloadManager.COLUMN_TOTAL_SIZE_BYTES) ?: 0L
            val rawStatus = intValue(DownloadManager.COLUMN_STATUS) ?: DOWNLOAD_NOT_FOUND
            DownloadSnapshot(
                status = rawStatus,
                progress = if (rawStatus == DownloadManager.STATUS_SUCCESSFUL) {
                    100
                } else if (total > 0) {
                    (downloaded * 100 / total).toInt().coerceIn(0, 100)
                } else 0,
                bytes = downloaded,
                total = total,
                fileName = textValue(DownloadManager.COLUMN_TITLE),
                localUri = textValue(DownloadManager.COLUMN_LOCAL_URI)
            )
        }
    }
}
