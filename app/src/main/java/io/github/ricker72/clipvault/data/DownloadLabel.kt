package io.github.ricker72.clipvault.data

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

/**
 * Descripción estable de una descarga creada por la app.
 *
 * `Legacy` conserva etiquetas anteriores a la localización y también las
 * entradas desconocidas creadas fuera del selector de formatos.
 */
@Parcelize
internal sealed interface DownloadLabelSpec : Parcelable {
    @Parcelize
    data class VideoQuality(val quality: String) : DownloadLabelSpec

    @Parcelize
    data class Images(val count: Int) : DownloadLabelSpec

    @Parcelize
    data object Audio : DownloadLabelSpec

    @Parcelize
    data class Legacy(val value: String) : DownloadLabelSpec

    companion object {
        private val VIDEO_PATTERN = Regex("""^Video\s+(.+)$""", RegexOption.IGNORE_CASE)
        private val IMAGES_PATTERN =
            Regex("""^(?:Im[aá]genes?|Images?)\s*\((\d+)\)$""", RegexOption.IGNORE_CASE)
        private val AUDIO_PATTERN = Regex("""^Audio\s+MP3$""", RegexOption.IGNORE_CASE)

        /** Reconstruye la especificación a partir de una etiqueta historicada. */
        fun fromLegacy(raw: String?): DownloadLabelSpec? {
            val value = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
            IMAGES_PATTERN.matchEntire(value)?.groupValues?.get(1)?.toIntOrNull()?.let {
                return Images(it)
            }
            VIDEO_PATTERN.matchEntire(value)?.groupValues?.get(1)?.let {
                return VideoQuality(it.trim())
            }
            if (AUDIO_PATTERN.matches(value)) return Audio
            return null
        }
    }
}
