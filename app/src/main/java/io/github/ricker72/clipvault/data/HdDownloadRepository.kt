package io.github.ricker72.clipvault.data

import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull

/** Fases del trabajo de descarga HD, incluido el muxing local. */
internal enum class HdPhase {
    DOWNLOADING_VIDEO,
    DOWNLOADING_AUDIO,
    MUXING,
    PUBLISHING,
    DONE,
    FAILED,
    CANCELLED
}

/** Estado observable de un trabajo HD, sin tipos de Android para poder probarlo en JVM. */
internal data class HdJobState(
    val jobId: String,
    val phase: HdPhase,
    val fileName: String,
    val label: String = "",
    val labelSpec: DownloadLabelSpec = DownloadLabelSpec.Legacy(label),
    val bytes: Long = 0L,
    val total: Long = 0L,
    val localUri: String? = null,
    val error: String? = null
) {
    val progress: Int
        get() = when (phase) {
            HdPhase.MUXING, HdPhase.PUBLISHING, HdPhase.DONE -> 100
            else -> if (total > 0L) (bytes * 100 / total).toInt().coerceIn(0, 100) else 0
        }

    val isFinished: Boolean
        get() = phase == HdPhase.DONE || phase == HdPhase.FAILED || phase == HdPhase.CANCELLED
}

/**
 * Registro en memoria de los trabajos HD.
 *
 * El servicio en primer plano es el único productor de estado; la UI se limita
 * a observarlo. Los manejadores de cancelación se registran mientras el trabajo
 * está vivo y se retiran al terminar.
 */
internal object HdDownloadRepository {

    private val _states = MutableStateFlow<Map<String, HdJobState>>(emptyMap())
    val states: StateFlow<Map<String, HdJobState>> = _states.asStateFlow()

    private val cancelHandlers = ConcurrentHashMap<String, () -> Unit>()

    fun update(state: HdJobState) {
        _states.update { current -> current + (state.jobId to state) }
    }

    fun state(jobId: String): HdJobState? = _states.value[jobId]

    /**
     * Espera al primer estado publicado para [jobId].
     *
     * El servicio publica su primer estado desde una corrutina, así que la UI
     * puede abrir la pantalla de progreso antes de que exista. Sin esta espera,
     * el primer sondeo veía `null`, lo interpretaba como "descarga no
     * encontrada" y dejaba de actualizar un trabajo que seguía vivo.
     */
    suspend fun awaitState(jobId: String, timeoutMillis: Long = 5_000L): HdJobState? =
        withTimeoutOrNull(timeoutMillis) {
            states.first { it[jobId] != null }[jobId]
        }

    fun registerCancel(jobId: String, handler: () -> Unit) {
        cancelHandlers[jobId] = handler
    }

    fun unregisterCancel(jobId: String) {
        cancelHandlers.remove(jobId)
    }

    fun cancel(jobId: String) {
        cancelHandlers.remove(jobId)?.invoke()
    }
}
