package io.github.ricker72.clipvault.ui.compress

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import io.github.ricker72.clipvault.R
import java.io.File

internal fun compressedContentUri(context: Context, path: String): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))

/** Comparte un video comprimido concediendo lectura temporal al destino. */
internal fun shareCompressed(context: Context, path: String, chooserTitle: String) {
    val uri = compressedContentUri(context, path)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(Intent.createChooser(send, chooserTitle))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.toast_no_app_to_open, Toast.LENGTH_SHORT).show()
    }
}

/** Abre un video comprimido con la app que el usuario tenga para reproducir. */
internal fun openCompressed(context: Context, path: String) {
    val uri = compressedContentUri(context, path)
    val view = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "video/mp4")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    try {
        context.startActivity(view)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.toast_no_app_to_open, Toast.LENGTH_SHORT).show()
    }
}
