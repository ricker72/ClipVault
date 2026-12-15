package io.github.ricker72.clipvault.data.facebook

import android.os.Parcelable
import androidx.compose.runtime.Immutable
import io.github.ricker72.clipvault.data.VideoQuality
import kotlinx.parcelize.Parcelize

/**
 * Nivel de calidad de vídeo solicitado por el usuario.
 * Cada nivel incluye una etiqueta legible y la altura mínima en píxeles.
 */
enum class QualityLevel(val label: String, val height: Int) {
    HD_1080("HD 1080p", 1080),
    HD_720("HD 720p", 720),
    SD_480("SD 480p", 480),
    LOW_240("Low 240p", 240)
}

/** Tipo de medio detectado en la publicación de Facebook. */
enum class FacebookMediaType {
    VIDEO,
    REEL,
    STORY,
    IMAGE,
    CAROUSEL
}

/**
 * Resultado de una operación de descarga directa.
 */
sealed class DownloadResult {
    @Immutable
    @Parcelize
    data class Success(
        val filePath: String,
        val quality: String
    ) : DownloadResult(), Parcelable

    @Immutable
    @Parcelize
    data class Failure(
        val reason: String,
        val cause: Throwable? = null
    ) : DownloadResult(), Parcelable
}

/**
 * Modelo unificado de medio de Facebook extraído de la página pública.
 *
 * @param sourceUrl URL original (normalizada) de la publicación.
 * @param title Título o descripción de la publicación.
 * @param type Tipo de medio detectado (VIDEO, REEL, STORY, IMAGE, CAROUSEL).
 * @param videoQualidades Calidades de vídeo disponibles (vacío para imágenes).
 * @param imageUrls URLs de imágenes (para IMAGE y CAROUSEL).
 * @param requiresCookies True si el contenido requiere autenticación.
 */
@Immutable
@Parcelize
data class FacebookMedia(
    val sourceUrl: String,
    val title: String,
    val type: FacebookMediaType,
    val videoQualities: List<VideoQuality> = emptyList(),
    val imageUrls: List<String> = emptyList(),
    val requiresCookies: Boolean = false
) : Parcelable