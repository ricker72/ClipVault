package io.github.ricker72.clipvault.ui.downloads

import androidx.compose.runtime.Immutable
import io.github.ricker72.clipvault.data.DownloadFormat
import io.github.ricker72.clipvault.data.DownloadOutcome
import io.github.ricker72.clipvault.data.DownloadPhase
import io.github.ricker72.clipvault.data.DownloadRecord
import io.github.ricker72.clipvault.data.DownloadSnapshot
import io.github.ricker72.clipvault.data.aggregateOutcome
import io.github.ricker72.clipvault.data.isTerminalOutcome

/** Estado calculado de una descarga: el motor manda, el historial es el respaldo. */
@Immutable
internal data class DownloadItemState(
    val snapshot: DownloadSnapshot,
    val outcome: DownloadOutcome,
    val cancelled: Boolean = false
)

@Immutable
internal data class DownloadSections(
    val active: List<DownloadRecord>,
    val history: List<DownloadRecord>
)

internal enum class DownloadStatusTone { SUCCESS, ERROR, WARNING, ACCENT }

internal fun isActiveOutcome(outcome: DownloadOutcome): Boolean =
    !isTerminalOutcome(outcome)

internal fun DownloadRecord.effectiveState(live: DownloadItemState?): DownloadItemState {
    val base = live ?: run {
        val snapshot = lastSnapshot ?: DownloadSnapshot()
        DownloadItemState(snapshot, aggregateOutcome(listOf(snapshot)))
    }
    // Si el motor ya no conoce un trabajo completado, el historial conserva el
    // ultimo snapshot bueno para no perder el archivo abrible.
    val kept = if (
        base.outcome == DownloadOutcome.NOT_FOUND &&
        !cancelled &&
        lastSnapshot != null &&
        aggregateOutcome(listOf(lastSnapshot)) == DownloadOutcome.DONE
    ) {
        DownloadItemState(lastSnapshot, DownloadOutcome.DONE)
    } else {
        base
    }
    return if (cancelled) kept.copy(cancelled = true) else kept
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

/**
 * Snapshots que ya terminaron y aun no estan persistidos.
 * La UI usa este mapa para escribir el historial una sola vez por tick.
 */
internal fun finishedSnapshots(
    records: List<DownloadRecord>,
    states: Map<String, DownloadItemState>
): Map<String, DownloadSnapshot> = buildMap {
    records.forEach { record ->
        val state = record.effectiveState(states[record.id])
        if (state.cancelled || !isTerminalOutcome(state.outcome)) return@forEach
        if (record.lastSnapshot != state.snapshot) put(record.id, state.snapshot)
    }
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
