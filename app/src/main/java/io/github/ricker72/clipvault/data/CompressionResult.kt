package io.github.ricker72.clipvault.data

/** Perfiles de compresión con valor CRF (menor = mejor calidad, mayor archivo). */
enum class CompressionPreset(val crf: Int) {
    HIGH_FIDELITY_CRF_20(20),
    BALANCED_CRF_23(23),
    MAXIMUM_SAVING_CRF_26(26)
}

/** Resultado de una compresión de video. */
data class CompressionResult(
    val originalBytes: Long,
    val compressedBytes: Long,
    val savedPercentage: Int,
    val usedAudioFallback: Boolean = false
)

/**
 * Ahorro porcentual sin dividir entre cero.
 *
 * Un original vacío o ilegible devuelve `0` en vez de `NaN`/excepción.
 */
internal fun savedPercentage(originalBytes: Long, compressedBytes: Long): Int {
    if (originalBytes <= 0L) return 0
    val ratio = (originalBytes - compressedBytes).toDouble() / originalBytes
    return (ratio * 100.0).toInt()
}
