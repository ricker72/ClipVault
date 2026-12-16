package io.github.ricker72.clipvault.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.DOWNLOAD_FOLDER
import io.github.ricker72.clipvault.data.localizedException
import java.io.File
import java.io.IOException

/**
 * Publica el MP4 final en `Descargas/clipvault/`.
 *
 * En Android 10+ usa `MediaStore` (sin permisos). En Android 7–9 escribe en la
 * carpeta pública, que requiere `WRITE_EXTERNAL_STORAGE` limitado a API 28.
 */
internal object MediaPublisher {

    fun publish(context: Context, source: File, fileName: String): Uri {
        if (!source.isFile || source.length() <= 0L) {
            throw localizedException(R.string.error_empty_output_file)
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            publishWithMediaStore(context, source, fileName)
        } else {
            publishLegacy(context, source, fileName)
        }
    }

    private fun publishWithMediaStore(context: Context, source: File, fileName: String): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, MIME_MP4)
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOAD_FOLDER"
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Downloads.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val uri = resolver.insert(collection, values)
            ?: throw localizedException(R.string.error_create_download_file)

        try {
            val output = resolver.openOutputStream(uri)
                ?: throw localizedException(R.string.error_open_download_file)
            output.use { stream ->
                source.inputStream().use { input -> input.copyTo(stream) }
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (error: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw error
        }
        return uri
    }

    /** En API 24–28 se publica con FileProvider para no exponer un `file://`. */
    // getExternalStoragePublicDirectory deprecated in API 29 but required for API 24-28 support
    @Suppress("DEPRECATION")
    private fun publishLegacy(context: Context, source: File, fileName: String): Uri {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val folder = File(downloads, DOWNLOAD_FOLDER)
        if (!folder.exists() && !folder.mkdirs()) {
            throw localizedException(R.string.error_create_downloads_directory)
        }
        val target = File(folder, fileName)
        source.copyTo(target, overwrite = true)
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            target
        )
    }

    private const val MIME_MP4 = "video/mp4"
}
