package com.tiktokdownloader.app.ui.downloads

import com.tiktokdownloader.app.data.DownloadFormat
import com.tiktokdownloader.app.data.DownloadOutcome
import com.tiktokdownloader.app.data.DownloadPhase
import com.tiktokdownloader.app.data.DownloadRecord
import com.tiktokdownloader.app.data.DownloadSnapshot
import com.tiktokdownloader.app.data.aggregateOutcome

/** Estado calculado de una descarga: el motor manda, el historial es el respaldo. */
internal data class DownloadItemState(
    val snapshot: DownloadSnapshot,
    val outcome: DownloadOutcome,
    val cancelled: Boolean = false
)

internal data class DownloadSections(
    val active: List<DownloadRecord>,
    val history: List<DownloadRecord>
)

internal enum class DownloadStatusTone { SUCCESS, ERROR, WARNING, ACCENT }

internal fun isActiveOutcome(outcome: DownloadOutcome): Boolean =
    outcome == DownloadOutcome.PENDING || outcome == DownloadOutcome.PAUSED

internal fun DownloadRecord.effectiveState(live: DownloadItemState?): DownloadItemState {
    val base = live ?: run {
        val snapshot = lastSnapshot ?: DownloadSnapshot()
        DownloadItemState(snapshot, aggregateOutcome(listOf(snapshot)))
    }
    return if (cancelled) base.copy(cancelled = true) else base
}

internal fun partitionDownloads(
    records: List<DownloadRecord>,
    states: Map<String, DownloadItemState>
): DownloadSections {
    val sorted = records.sortedByDescending { it.createdAt }
    val (active, history) = sorted.partition { record ->
        val state = record.effectiveState(states[record.id])
        !state.cancelled && isActiveOutcome(state.outcome)
    }
    return DownloadSections(active = active, history = history)
}

internal fun downloadCenterLabel(
    outcome: DownloadOutcome,
    phase: DownloadPhase,
    cancelled: Boolean = false
): String = when {
    cancelled -> "Cancelada"
    outcome == DownloadOutcome.DONE -> "Completado"
    outcome == DownloadOutcome.FAILED -> "Error en la descarga"
    outcome == DownloadOutcome.NOT_FOUND -> "No disponible"
    phase == DownloadPhase.POST_PROCESSING -> "Procesando"
    outcome == DownloadOutcome.PAUSED -> "En pausa"
    else -> "Descargando"
}

internal fun formatBadge(format: DownloadFormat): String = when (format) {
    DownloadFormat.VIDEO -> "MP4"
    DownloadFormat.IMAGE -> "IMAGEN"
    DownloadFormat.AUDIO -> "MP3"
}

internal fun statusTone(
    outcome: DownloadOutcome,
    cancelled: Boolean = false
): DownloadStatusTone = when {
    cancelled -> DownloadStatusTone.WARNING
    outcome == DownloadOutcome.DONE -> DownloadStatusTone.SUCCESS
    outcome == DownloadOutcome.FAILED || outcome == DownloadOutcome.NOT_FOUND ->
        DownloadStatusTone.ERROR
    outcome == DownloadOutcome.PAUSED -> DownloadStatusTone.WARNING
    else -> DownloadStatusTone.ACCENT
}
