package io.github.ricker72.clipvault.ui.downloads

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.DownloadFormat
import io.github.ricker72.clipvault.data.DownloadLabelSpec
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

internal enum class CenterStatusLabel {
    CANCELLED,
    COMPLETED,
    FAILED,
    NOT_FOUND,
    PROCESSING,
    PAUSED,
    DOWNLOADING
}

@StringRes
internal fun CenterStatusLabel.res(): Int = when (this) {
    CenterStatusLabel.CANCELLED -> R.string.status_cancelled
    CenterStatusLabel.COMPLETED -> R.string.status_completed
    CenterStatusLabel.FAILED -> R.string.status_failed
    CenterStatusLabel.NOT_FOUND -> R.string.status_unavailable
    CenterStatusLabel.PROCESSING -> R.string.status_processing
    CenterStatusLabel.PAUSED -> R.string.status_paused
    CenterStatusLabel.DOWNLOADING -> R.string.status_downloading
}

@StringRes
internal fun formatBadgeResource(format: DownloadFormat): Int = when (format) {
    DownloadFormat.VIDEO -> R.string.format_video
    DownloadFormat.IMAGE -> R.string.format_image
    DownloadFormat.AUDIO -> R.string.format_audio
}

/** Versión pura para tests JVM: devuelve copy en español sin recursos Android. */
internal fun formatBadge(format: DownloadFormat): String = when (format) {
    DownloadFormat.VIDEO -> "MP4"
    DownloadFormat.IMAGE -> "IMAGEN"
    DownloadFormat.AUDIO -> "MP3"
}

@PluralsRes
internal val imageCountPluralRes: Int = R.plurals.image_count

@StringRes
internal fun downloadTitleResource(spec: DownloadLabelSpec): Int? = when (spec) {
    is DownloadLabelSpec.VideoQuality -> R.string.download_label_video
    is DownloadLabelSpec.Images -> null
    DownloadLabelSpec.Audio -> R.string.download_label_audio
    is DownloadLabelSpec.Legacy -> null
}

internal fun downloadStatusLabel(
    outcome: DownloadOutcome,
    phase: DownloadPhase,
    cancelled: Boolean = false
): CenterStatusLabel = when {
    cancelled -> CenterStatusLabel.CANCELLED
    outcome == DownloadOutcome.DONE -> CenterStatusLabel.COMPLETED
    outcome == DownloadOutcome.FAILED -> CenterStatusLabel.FAILED
    outcome == DownloadOutcome.NOT_FOUND -> CenterStatusLabel.NOT_FOUND
    phase == DownloadPhase.POST_PROCESSING -> CenterStatusLabel.PROCESSING
    outcome == DownloadOutcome.PAUSED -> CenterStatusLabel.PAUSED
    else -> CenterStatusLabel.DOWNLOADING
}

/** Versión pura para tests JVM: devuelve copy en español sin recursos Android. */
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

internal fun labelSpecForRecord(record: DownloadRecord): DownloadLabelSpec =
    record.labelSpec.takeIf { it !is DownloadLabelSpec.Legacy || it.value.isNotBlank() }
        ?: DownloadLabelSpec.fromLegacy(record.label)
        ?: DownloadLabelSpec.Legacy(record.label)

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
