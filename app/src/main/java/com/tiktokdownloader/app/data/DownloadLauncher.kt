package com.tiktokdownloader.app.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment

object DownloadLauncher {

    /** Encola una descarga y devuelve el ID para poder consultar su progreso. */
    fun enqueue(
        context: Context,
        url: String,
        fileName: String,
        description: String
    ): Result<Long> = runCatching {
        val request = DownloadManager.Request(Uri.parse(url)).apply {
            setTitle(fileName)
            setDescription(description)
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, downloadRelativePath(fileName))
        }
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        manager.enqueue(request)
    }
}
