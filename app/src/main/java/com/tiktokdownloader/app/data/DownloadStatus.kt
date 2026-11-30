package com.tiktokdownloader.app.data

import android.app.DownloadManager

/** Valor propio para representar que DownloadManager ya no tiene la fila. */
internal const val DOWNLOAD_NOT_FOUND = -1

internal enum class DownloadOutcome { PENDING, PAUSED, DONE, FAILED, NOT_FOUND }

internal data class DownloadSnapshot(
    val status: Int = DownloadManager.STATUS_PENDING,
    val progress: Int = 0,
    val bytes: Long = 0L,
    val total: Long = 0L,
    val fileName: String? = null,
    val localUri: String? = null
)

/** Estado agregado que consume la UI, tanto para un archivo como para un carrusel. */
internal fun aggregateOutcome(snapshots: List<DownloadSnapshot>): DownloadOutcome = when {
    snapshots.isEmpty() || snapshots.any { it.status == DOWNLOAD_NOT_FOUND } -> DownloadOutcome.NOT_FOUND
    snapshots.any { it.status == DownloadManager.STATUS_FAILED } -> DownloadOutcome.FAILED
    snapshots.all { it.status == DownloadManager.STATUS_SUCCESSFUL } -> DownloadOutcome.DONE
    snapshots.any { it.status == DownloadManager.STATUS_PAUSED } -> DownloadOutcome.PAUSED
    else -> DownloadOutcome.PENDING
}

internal fun mergeSnapshots(snapshots: List<DownloadSnapshot>): DownloadSnapshot {
    if (snapshots.isEmpty()) return DownloadSnapshot(status = DOWNLOAD_NOT_FOUND)
    val totalBytes = snapshots.sumOf { it.total }
    val downloaded = snapshots.sumOf { it.bytes }
    return DownloadSnapshot(
        status = snapshots.first().status,
        progress = if (snapshots.size == 1) {
            snapshots.first().progress
        } else {
            snapshots.sumOf { it.progress } / snapshots.size
        },
        bytes = downloaded,
        total = totalBytes,
        fileName = snapshots.firstNotNullOfOrNull { it.fileName },
        localUri = snapshots.firstNotNullOfOrNull { it.localUri }
    )
}
