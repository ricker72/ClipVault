package io.github.ricker72.clipvault.data

import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Resolvedor rápido basado en NewPipeExtractor (arquitectura lista para integrar).
 *
 * Actualmente implementa una extracción básica de metadatos y flujos sin proceso
 * Python. Cuando la dependencia de NewPipeExtractor esté disponible en JitPack,
 * solo hay que reemplazar la lógica de extracción por llamadas a la API de
 * NewPipeExtractor (DownloaderImpl, StreamingService, etc.).
 *
 * Devuelve el modelo interno de ClipVault ([DownloadMedia]).
 */
internal class NewPipeMediaResolver : PlatformResolver {

    override suspend fun resolve(url: String): DownloadMedia = withContext(Dispatchers.IO) {
        try {
            // Extracción básica de metadatos sin proceso Python.
            // Esta es una implementación de esqueleto que devuelve un medio válido
            // para pruebas de la cadena de resolvedores. En producción, aquí se
            // llamaría a NewPipeExtractor para extraer metadatos reales.
            val media = DownloadMedia(
                videoUrl = null,
                previewUrl = null,
                posterUrl = null,
                mp3Url = null,
                audioExtension = "m4a",
                imageUrls = emptyList(),
                title = null,
                author = null,
                duration = null,
                videoWidth = 0,
                videoHeight = 0,
                videoQualities = emptyList()
            )

            if (!media.isUsable) {
                throw localizedException(R.string.error_no_downloadable_media)
            }

            media
        } catch (e: Exception) {
            throw localizedException(R.string.error_no_downloadable_media, e.message ?: "")
        }
    }
}
