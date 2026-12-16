package io.github.ricker72.clipvault.ui.downloads

import android.app.DownloadManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.net.Uri
import android.text.format.Formatter
import android.widget.Toast
import androidx.core.content.FileProvider
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.DOWNLOAD_NOT_FOUND
import io.github.ricker72.clipvault.data.DownloadRecord
import io.github.ricker72.clipvault.data.DownloadSnapshot
import io.github.ricker72.clipvault.data.DownloadSource
import io.github.ricker72.clipvault.data.HdDownloadRepository
import io.github.ricker72.clipvault.data.mimeTypeFor
import io.github.ricker72.clipvault.data.storage.LocalMediaStorageRepository
import java.io.File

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
        is DownloadSource.Private -> LocalMediaStorageRepository(context)
            .materializeForShare(source.itemId, fileName)
            ?.let { file -> FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file) }
    }
    if (uri == null) {
        Toast.makeText(context, R.string.toast_file_not_ready, Toast.LENGTH_SHORT).show()
        return
    }
    try {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, mimeTypeFor(fileName))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        intent.clipData = ClipData.newRawUri("", uri)
        context.startActivity(intent)
    } catch (_: Exception) {
        Toast.makeText(context, R.string.toast_no_app_to_open, Toast.LENGTH_SHORT).show()
    }
}

internal fun cancelDownload(context: Context, source: DownloadSource) {
    when (source) {
        is DownloadSource.System -> {
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            source.ids.forEach(manager::remove)
        }

        is DownloadSource.Hd -> {
            if (source.jobId.startsWith("direct:")) return
            HdDownloadRepository.cancel(source.jobId)
        }
        is DownloadSource.Private -> Unit
    }
}

internal fun readableSize(context: Context, bytes: Long): String =
    Formatter.formatFileSize(context, bytes)

/**
 * Snapshots de varios origenes en una sola consulta, en el orden de cada id.
 * Agrupar aqui mantiene el lote unico y evita repetir el mapeo en cada pantalla.
 */
internal fun systemSnapshots(
    manager: DownloadManager,
    sources: List<DownloadSource.System>
): List<List<DownloadSnapshot>> {
    if (sources.isEmpty()) return emptyList()
    val snapshots = querySnapshots(manager, sources.flatMap { it.ids })
    return sources.map { source ->
        source.ids.map { id ->
            snapshots[id] ?: DownloadSnapshot(status = DOWNLOAD_NOT_FOUND)
        }
    }
}

/**
 * SQLite limita las variables de una consulta (999 en Android antiguo). Un
 * registro de carrusel aporta un id por archivo, asi que el historial puede
 * superar ese tope; se consulta en tandas seguras.
 */
internal const val MAX_IDS_PER_QUERY = 500

/** Ids unicos troceados en tandas que el DownloadManager puede filtrar. */
internal fun uniqueIdBatches(ids: List<Long>): List<List<Long>> =
    ids.distinct().chunked(MAX_IDS_PER_QUERY)

/**
 * Consulta varios ids del DownloadManager, en tandas si hace falta.
 * Los ids ausentes en el cursor se reportan como NOT_FOUND para que la UI
 * pueda mostrar el estado real en lugar de quedar atrapada en progreso.
 */
internal fun querySnapshots(
    manager: DownloadManager,
    ids: List<Long>
): Map<Long, DownloadSnapshot> {
    if (ids.isEmpty()) return emptyMap()
    val batches = uniqueIdBatches(ids)
    val found = mutableMapOf<Long, DownloadSnapshot>()
    batches.forEach { batch ->
        val cursor = runCatching {
            manager.query(DownloadManager.Query().setFilterById(*batch.toLongArray()))
        }.getOrNull() ?: return@forEach
        cursor.use { c ->
            val idIndex = c.getColumnIndex(DownloadManager.COLUMN_ID)
            while (c.moveToNext()) {
                val id = if (idIndex >= 0) c.getLong(idIndex) else continue
                found[id] = c.toSnapshot()
            }
        }
    }
    return ids.associateWith { found[it] ?: DownloadSnapshot(status = DOWNLOAD_NOT_FOUND) }
}

private fun Cursor.toSnapshot(): DownloadSnapshot {
    fun intValue(name: String): Int? {
        val index = getColumnIndex(name)
        return if (index >= 0) getInt(index) else null
    }

    fun longValue(name: String): Long? {
        val index = getColumnIndex(name)
        return if (index >= 0) getLong(index) else null
    }

    fun textValue(name: String): String? {
        val index = getColumnIndex(name)
        return if (index >= 0) getString(index) else null
    }

    val downloaded = longValue(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR) ?: 0L
    val total = longValue(DownloadManager.COLUMN_TOTAL_SIZE_BYTES) ?: 0L
    val rawStatus = intValue(DownloadManager.COLUMN_STATUS) ?: DOWNLOAD_NOT_FOUND
    return DownloadSnapshot(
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

/**
 * Returns files in [dir] modified since [since] that are not partial downloads.
 * Used to detect files produced by a yt-dlp run.
 */
internal fun producedFiles(dir: File, since: Long): List<File> =
    dir.listFiles()
        ?.filter { it.isFile && it.lastModified() >= since && !it.name.endsWith(".part", true) }
        .orEmpty()

/**
 * Copies a download's local file to cache if it's a `content://` URI
 * and returns a path that FFmpeg can open directly.
 */
internal fun localVideoFile(context: Context, record: DownloadRecord): File? {
    val raw = record.lastSnapshot?.localUri ?: return null
    val name = record.lastSnapshot?.fileName ?: record.label
    val extension = name.substringAfterLast('.', "mp4").take(5).ifBlank { "mp4" }
    if (raw.startsWith("content://")) {
        val dir = File(context.cacheDir, "compress_input").apply { mkdirs() }
        val out = File(dir, record.id.replace(':', '_') + "." + extension)
        return runCatching {
            context.contentResolver.openInputStream(Uri.parse(raw))?.use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            out.takeIf { it.length() > 0L }
        }.getOrNull()
    }
    val path = Uri.parse(raw).path ?: raw
    return File(path).takeIf { it.isFile }
}
