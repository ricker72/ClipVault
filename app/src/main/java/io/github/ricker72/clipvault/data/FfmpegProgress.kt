package io.github.ricker72.clipvault.data

internal object FfmpegProgress {

    /**
     * FFmpeg escribe `out_time_us`/`out_time_ms` en microsegundos (el nombre
     * `_ms` es histórico y engañoso). Devuelve el porcentaje 0..99 para no
     * declarar completo un archivo truncado; el 100 solo llega con
     * `progress=end`.
     */
    fun percent(line: String, durationMs: Long): Float? {
        if (durationMs <= 0L) return null
        val key = line.substringBefore('=').trim()
        if (key != "out_time_us" && key != "out_time_ms") return null
        val micros = line.substringAfter('=', "").trim().toLongOrNull() ?: return null
        if (micros < 0L) return null
        val totalMicros = durationMs * 1000.0
        return (micros / totalMicros * 100.0).toFloat().coerceIn(0f, 99f)
    }

    fun isEnd(line: String): Boolean = line.trim() == "progress=end"
}
