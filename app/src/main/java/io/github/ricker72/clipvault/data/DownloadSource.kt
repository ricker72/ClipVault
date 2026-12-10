package io.github.ricker72.clipvault.data

import android.os.Parcelable
import androidx.compose.runtime.Immutable
import kotlinx.parcelize.Parcelize

/**
 * Origen de una descarga en curso.
 *
 * `System` representa archivos que gestiona `DownloadManager`; `Hd` apunta al
 * trabajo del servicio en primer plano que descarga y une audio y vídeo.
 */
@Immutable
@Parcelize
internal sealed interface DownloadSource : Parcelable {

    @Parcelize
    data class System(val ids: List<Long>) : DownloadSource

    @Parcelize
    data class Hd(val jobId: String) : DownloadSource

    @Parcelize
    data class Private(val itemId: String, val filePath: String) : DownloadSource
}
