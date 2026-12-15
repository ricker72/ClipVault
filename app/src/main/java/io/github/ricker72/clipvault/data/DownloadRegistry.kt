package io.github.ricker72.clipvault.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import io.github.ricker72.clipvault.data.local.LibraryRepository

/**
 * Registro de descargas de la app.
 *
 * Es la unica fuente de verdad para la pestana Descargas: conserva el historial
 * entre sesiones y se actualiza cuando el motor reporta un estado terminal. No
 * inicia ni cancela trabajos; eso sigue en `DownloadLauncher` y `HdDownloadRepository`.
 */
internal object DownloadRegistry {

    private const val TAG = "DownloadRegistry"
    private const val MAX_RECORDS = DownloadRecordCodec.MAX_RECORDS

    private val lock = Any()
    private val _records = MutableStateFlow<List<DownloadRecord>>(emptyList())
    val records: StateFlow<List<DownloadRecord>> = _records.asStateFlow()

    private var store: DownloadHistoryStore? = null
    private var library: LibraryRepository? = null

    fun ensureLoaded(context: Context) {
        synchronized(lock) {
            if (store != null) return
            val history = DownloadHistoryStore(context)
            store = history
            val records = history.read()
                .distinctBy { it.id }
                .sortedByDescending { it.createdAt }
                .take(MAX_RECORDS)
            _records.value = records
            val repository = LibraryRepository(context)
            library = repository
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { repository.migrateLegacy(records) }
            }
        }
    }

    fun add(context: Context, record: DownloadRecord) {
        Log.d(TAG, "add() called: id=${record.id}, platform=${record.platform}, label=${record.label}")
        ensureLoaded(context)
        mutate { current ->
            val next = (listOf(record) + current.filterNot { it.id == record.id }).take(MAX_RECORDS)
            Log.d(TAG, "add() mutated: count=${next.size}, first=${next.firstOrNull()?.id}")
            next
        }
    }

    fun saveSnapshot(context: Context, id: String, snapshot: DownloadSnapshot) {
        saveSnapshots(context, mapOf(id to snapshot))
    }

    /**
     * Guarda varios snapshots en una sola mutacion para que un tick con varias
     * descargas terminadas no reescriba el historial una vez por archivo.
     */
    fun saveSnapshots(context: Context, snapshots: Map<String, DownloadSnapshot>) {
        if (snapshots.isEmpty()) return
        ensureLoaded(context)
        mutate { current -> applySnapshots(current, snapshots) }
    }

    /**
     * Marca una descarga como cancelada por el usuario.
     *
     * El motor puede seguir devolviendo el ultimo progreso activo (o dejar de
     * conocer el trabajo), asi que el historial conserva la intencion para que
     * la tarjeta no quede atrapada en "En curso".
     */
    fun markCancelled(context: Context, id: String) {
        ensureLoaded(context)
        mutate { current ->
            current.map { record ->
                if (record.id == id && !record.cancelled) record.copy(cancelled = true) else record
            }
        }
    }

    /** Quita registros del historial; nunca elimina archivos del dispositivo. */
    fun remove(context: Context, ids: Collection<String>) {
        ensureLoaded(context)
        if (ids.isEmpty()) return
        val toRemove = ids.toSet()
        mutate { current -> current.filterNot { it.id in toRemove } }
    }

    private fun mutate(transform: (List<DownloadRecord>) -> List<DownloadRecord>) {
        synchronized(lock) {
            val next = transform(_records.value)
            if (next == _records.value) return
            _records.value = next
            store?.write(next)
            val repository = library
            if (repository != null) {
                CoroutineScope(Dispatchers.IO).launch {
                    runCatching { repository.migrateLegacy(next) }
                }
            }
        }
    }
}

/**
 * Aplica un mapa de snapshots en una sola pasada. Los ids desconocidos se
 * ignoran y los snapshots ya iguales no reescriben el registro; asi el
 * historial conserva orden y no se toca si no hay cambios reales.
 */
internal fun applySnapshots(
    records: List<DownloadRecord>,
    snapshots: Map<String, DownloadSnapshot>
): List<DownloadRecord> = records.map { record ->
    val snapshot = snapshots[record.id]
    if (snapshot != null && record.lastSnapshot != snapshot) {
        record.copy(lastSnapshot = snapshot)
    } else {
        record
    }
}
