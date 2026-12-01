package com.tiktokdownloader.app.data

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Origen de una descarga en curso.
 *
 * `System` representa archivos que gestiona `DownloadManager`; `Hd` apunta al
 * trabajo del servicio en primer plano que descarga y une audio y vídeo.
 */
@Parcelize
internal sealed interface DownloadSource : Parcelable {

    @Parcelize
    data class System(val ids: List<Long>) : DownloadSource

    @Parcelize
    data class Hd(val jobId: String) : DownloadSource
}
