package io.github.ricker72.clipvault.data

import android.app.DownloadManager
import android.util.Log
import androidx.compose.runtime.Immutable

/** Valor propio para representar que DownloadManager ya no tiene la fila. */
internal const val DOWNLOAD_NOT_FOUND = -1

internal enum class DownloadOutcome { PENDING, PAUSED, DONE, FAILED, NOT_FOUND }

/** Etapa visible para el usuario; el muxing no es una descarga de red. */
internal enum class DownloadPhase { DOWNLOADING, POST_PROCESSING, DONE }

@Immutable
internal data class DownloadSnapshot(
    val status: Int = DownloadManager.STATUS_PENDING,
    val progress: Int = 0,
    val bytes: Long = 0L,
    val total: Long = 0L,
    val fileName: String? = null,
    val localUri: String? = null,
    val phase: DownloadPhase = DownloadPhase.DOWNLOADING
)

/** Estado agregado que consume la UI, tanto para un archivo como para un carrusel. */
internal fun aggregateOutcome(snapshots: List<DownloadSnapshot>): DownloadOutcome = when {
    snapshots.isEmpty() || snapshots.any { it.status == DOWNLOAD_NOT_FOUND } -> DownloadOutcome.NOT_FOUND
    snapshots.any { it.status == DownloadManager.STATUS_FAILED } -> DownloadOutcome.FAILED
    snapshots.all { it.status == DownloadManager.STATUS_SUCCESSFUL } -> DownloadOutcome.DONE
    snapshots.any { it.status == DownloadManager.STATUS_PAUSED } -> DownloadOutcome.PAUSED
    else -> DownloadOutcome.PENDING
}

/** Estados que ya no van a cambiar sin una accion del usuario. */
internal fun isTerminalOutcome(outcome: DownloadOutcome): Boolean =
    outcome == DownloadOutcome.DONE ||
        outcome == DownloadOutcome.FAILED ||
        outcome == DownloadOutcome.NOT_FOUND

internal fun mergeSnapshots(snapshots: List<DownloadSnapshot>): DownloadSnapshot {
    if (snapshots.isEmpty()) return DownloadSnapshot(status = DOWNLOAD_NOT_FOUND)
    val totalBytes = snapshots.sumOf { it.total }
    val downloaded = snapshots.sumOf { it.bytes }
    val result = DownloadSnapshot(
        status = snapshots.first().status,
        progress = if (snapshots.size == 1) {
            snapshots.first().progress
        } else {
            snapshots.sumOf { it.progress } / snapshots.size
        },
        bytes = downloaded,
        total = totalBytes,
        fileName = snapshots.firstNotNullOfOrNull { it.fileName },
        localUri = snapshots.firstNotNullOfOrNull { it.localUri },
        phase = snapshots.first().phase
    )
    Log.d("DownloadStatus", "mergeSnapshots: count=${snapshots.size}, progress=${result.progress}, status=${result.status}, bytes=$downloaded, total=$totalBytes")
    return result
}

/** Traduce el trabajo HD al mismo modelo que consume la pantalla de progreso. */
internal fun HdJobState.toSnapshot(): DownloadSnapshot = DownloadSnapshot(
    status = when (phase) {
        HdPhase.DONE -> DownloadManager.STATUS_SUCCESSFUL
        HdPhase.FAILED, HdPhase.CANCELLED -> DownloadManager.STATUS_FAILED
        else -> DownloadManager.STATUS_RUNNING
    },
    progress = progress,
    bytes = bytes,
    total = total,
    fileName = fileName,
    localUri = localUri,
    phase = when (phase) {
        HdPhase.MUXING, HdPhase.PUBLISHING -> DownloadPhase.POST_PROCESSING
        HdPhase.DONE -> DownloadPhase.DONE
        else -> DownloadPhase.DOWNLOADING
    }
)
