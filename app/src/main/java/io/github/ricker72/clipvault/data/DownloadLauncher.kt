package io.github.ricker72.clipvault.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
import java.io.IOException

object DownloadLauncher {

    /** Encola una descarga y devuelve el ID para poder consultar su progreso. */
    fun enqueue(
        context: Context,
        url: String,
        fileName: String,
        description: String,
        allowedHosts: Set<String>
    ): Result<Long> = runCatching {
        if (!AllowedHosts.isAllowed(url, allowedHosts)) {
            throw localizedException(R.string.error_download_host_not_allowed)
        }
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            setTitle(fileName)
            setDescription(description)
            setMimeType(mimeTypeFor(fileName))
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, downloadRelativePath(fileName))
            // Sin User-Agent propio, algunos CDN de TikTok responden 204 sin cuerpo.
            mediaRequestHeaders(url).forEach { (name, value) ->
                addRequestHeader(name, value)
            }
        }
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        manager.enqueue(request)
    }
}
