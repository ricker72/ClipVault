package io.github.ricker72.clipvault.data

import android.content.Context
import android.util.Log
import androidx.core.content.ContextCompat
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.storage.PrivateDownloadCoordinator
import io.github.ricker72.clipvault.data.imageExtensionFromUrl
import io.github.ricker72.clipvault.service.HdDownloadRequest
import io.github.ricker72.clipvault.service.HdDownloadService
import io.github.ricker72.clipvault.ui.technicalLabel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Caso de uso desacoplado para encolar descargas desde cualquier punto de la app
 * (HomeScreen o QuickDownloadSheet) sin duplicar la lógica de DownloadLauncher,
 * HdDownloadService y DownloadRegistry.
 */
internal class QuickEnqueueUseCase(private val context: Context) {

    companion object {
        private const val TAG = "QuickEnqueueUseCase"
    }

    /** Explicit private path: streams the resolved media into the encrypted vault. */
    suspend fun enqueueVideoPrivate(
        platformName: String,
        quality: VideoQuality,
        media: DownloadMedia,
        onDownloadStarted: (Platform, DownloadSource, DownloadLabelSpec, DownloadPreview, String) -> Unit,
        onError: (String) -> Unit = {}
    ): Boolean {
        Log.d(TAG, "enqueueVideoPrivate: platform=$platformName, quality=${quality.label}, requiresMux=${quality.requiresMux}, videoUrl=${quality.videoUrl.take(80)}, audioUrl=${quality.audioUrl?.take(80) ?: "null"}")
        if (quality.videoUrl.isBlank()) {
            Log.w(TAG, "enqueueVideoPrivate: videoUrl is blank")
            onError(context.getString(R.string.toast_no_media))
            return false
        }
        val platform = Platform.from(platformName)
        val spec = DownloadLabelSpec.VideoQuality(quality.label)
        val technical = spec.technicalLabel()
        val itemId = UUID.randomUUID().toString()
        val preview = buildDownloadPreview(media, DownloadFormat.VIDEO)
        val allowedHosts = AllowedHosts.forPlatform(platform)
        return runCatching {
            Log.d(TAG, "Creating PrivateDownloadCoordinator")
            val coordinator = PrivateDownloadCoordinator(context)
            val path = withContext(Dispatchers.IO) {
                if (quality.requiresMux) {
                    Log.d(TAG, "Downloading muxed video+audio")
                    val audioUrl = quality.audioUrl
                    if (audioUrl.isNullOrBlank()) {
                        Log.w(TAG, "audioUrl is blank but requiresMux=true")
                        error(context.getString(R.string.toast_no_media))
                    }
                    coordinator.downloadMuxedToVault(
                        videoUrl = quality.videoUrl,
                        audioUrl = audioUrl,
                        itemId = itemId,
                        allowedHosts = allowedHosts
                    )
                } else {
                    Log.d(TAG, "Downloading single video stream")
                    coordinator.downloadHttps(quality.videoUrl, itemId, allowedHosts)
                }
            }
            Log.d(TAG, "Download completed, path=$path, calling onDownloadStarted")
            onDownloadStarted(platform, DownloadSource.Private(itemId, path), spec, preview, technical)
            true
        }.getOrElse {
            Log.e(TAG, "Download failed: ${it.message}", it)
            onError(it.message ?: context.getString(R.string.toast_download_start_failed))
            false
        }
    }

    fun enqueueAudioPrivate(
        platformName: String,
        media: DownloadMedia,
        onDownloadStarted: (Platform, DownloadSource, DownloadLabelSpec, DownloadPreview, String) -> Unit,
        onError: (String) -> Unit = {}
    ): Boolean = enqueuePrivateSingle(
        platformName = platformName,
        url = media.mp3Url,
        format = DownloadFormat.AUDIO,
        extension = media.audioExtension,
        preview = buildDownloadPreview(media, DownloadFormat.AUDIO),
        labelSpec = DownloadLabelSpec.Audio,
        onDownloadStarted = onDownloadStarted,
        onError = onError
    )

    suspend fun enqueueImagesPrivate(
        platformName: String,
        media: DownloadMedia,
        imageUrls: List<String> = media.imageUrls.ifEmpty { listOfNotNull(media.posterUrl) },
        onDownloadStarted: (Platform, DownloadSource, DownloadLabelSpec, DownloadPreview, String) -> Unit,
        onAdditionalDownloadStarted: (Platform, DownloadSource, DownloadLabelSpec, DownloadPreview, String) -> Unit = { _, _, _, _, _ -> },
        onError: (String) -> Unit = {}
    ): Boolean {
        val urls = imageUrls.distinct().filter { it.isNotBlank() }
        if (urls.isEmpty()) {
            onError(context.getString(R.string.toast_no_media))
            return false
        }

        val platform = Platform.from(platformName)
        val allowedHosts = AllowedHosts.forPlatform(platform)
        val coordinator = PrivateDownloadCoordinator(context)
        val saved = mutableListOf<Triple<String, String, String>>()
        var firstFailure: Throwable? = null

        urls.forEach { imageUrl ->
            val itemId = UUID.randomUUID().toString()
            runCatching {
                val path = withContext(Dispatchers.IO) {
                    coordinator.downloadHttps(imageUrl, itemId, allowedHosts)
                }
                saved += Triple(itemId, path, imageUrl)
            }.onFailure { error ->
                if (error is CancellationException) throw error
                if (firstFailure == null) firstFailure = error
            }
        }

        if (saved.isEmpty()) {
            onError(firstFailure?.message ?: context.getString(R.string.toast_download_start_failed))
            return false
        }

        saved.forEachIndexed { index, (itemId, path, imageUrl) ->
            val spec = DownloadLabelSpec.Images(1)
            val source = DownloadSource.Private(itemId, path)
            val preview = buildDownloadPreview(media, DownloadFormat.IMAGE, imageUrl)
            val label = spec.technicalLabel()
            if (index == 0) {
                onDownloadStarted(platform, source, spec, preview, label)
            } else {
                onAdditionalDownloadStarted(platform, source, spec, preview, label)
            }
        }

        firstFailure?.let {
            onError(it.message ?: context.getString(R.string.toast_download_start_failed))
        }
        return firstFailure == null
    }

    private fun enqueuePrivateSingle(
        platformName: String,
        url: String?,
        format: DownloadFormat,
        extension: String,
        preview: DownloadPreview,
        labelSpec: DownloadLabelSpec,
        onDownloadStarted: (Platform, DownloadSource, DownloadLabelSpec, DownloadPreview, String) -> Unit,
        onError: (String) -> Unit
    ): Boolean {
        Log.d(TAG, "enqueuePrivateSingle: platform=$platformName, format=$format, url=${url?.take(80) ?: "null"}")
        if (url.isNullOrBlank()) {
            Log.w(TAG, "enqueuePrivateSingle: url is null or blank")
            onError(context.getString(R.string.toast_no_media))
            return false
        }
        val platform = Platform.from(platformName)
        val itemId = UUID.randomUUID().toString()
        val allowedHosts = AllowedHosts.forPlatform(platform)
        return runCatching {
            Log.d(TAG, "Downloading $format via PrivateDownloadCoordinator")
            val path = PrivateDownloadCoordinator(context).downloadHttps(url, itemId, allowedHosts)
            Log.d(TAG, "Download completed, path=$path, calling onDownloadStarted")
            onDownloadStarted(platform, DownloadSource.Private(itemId, path), labelSpec, preview, labelSpec.technicalLabel())
            true
        }.getOrElse {
            Log.e(TAG, "Download failed: ${it.message}", it)
            onError(it.message ?: context.getString(R.string.toast_download_start_failed))
            false
        }
    }

    /**
     * Encola un vídeo. Si [quality.requiresMux] usa el servicio HD (HdDownloadService);
     * de lo contrario usa DownloadManager (DownloadLauncher).
     *
     * Devuelve true si se encoló correctamente, false si faltan permisos o no hay medios.
     */
    fun enqueueVideo(
        platformName: String,
        platformDisplayName: String,
        quality: VideoQuality,
        media: DownloadMedia,
        onDownloadStarted: (Platform, DownloadSource, DownloadLabelSpec, DownloadPreview, String) -> Unit,
        onError: (String) -> Unit = {}
    ): Boolean {
        if (quality.videoUrl.isBlank()) {
            onError(context.getString(R.string.toast_no_media))
            return false
        }

        val platform = Platform.from(platformName)
        val spec = DownloadLabelSpec.VideoQuality(quality.label)
        val technical = spec.technicalLabel()
        val fileName = mediaFileName(platform, DownloadFormat.VIDEO, "mp4", System.currentTimeMillis())
        val description = context.getString(
            R.string.download_description_video,
            quality.label,
            platform.displayName
        )
        val allowedHosts = AllowedHosts.forPlatform(platform)
        val preview = buildDownloadPreview(media, DownloadFormat.VIDEO)

        if (quality.requiresMux) {
            val missing = android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.P &&
                ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) != android.content.pm.PackageManager.PERMISSION_GRANTED
            if (missing) {
                onError(context.getString(R.string.toast_storage_permission))
                return false
            }
            val jobId = UUID.randomUUID().toString()
            HdDownloadService.start(
                context,
                HdDownloadRequest(
                    jobId = jobId,
                    platformName = platform.name,
                    fileName = fileName,
                    label = technical,
                    labelSpec = spec,
                    videoUrl = quality.videoUrl,
                    audioUrl = quality.audioUrl ?: "",
                    sizeBytes = quality.sizeBytes
                )
            )
            onDownloadStarted(
                platform,
                DownloadSource.Hd(jobId),
                spec,
                preview,
                technical
            )
        } else {
            DownloadLauncher.enqueue(
                context, quality.videoUrl, fileName, description, allowedHosts
            ).onSuccess { id ->
                onDownloadStarted(
                    platform,
                    DownloadSource.System(listOf(id)),
                    spec,
                    preview,
                    technical
                )
            }.onFailure { e ->
                onError(e.message ?: context.getString(R.string.toast_download_start_failed))
                return false
            }
        }
        return true
    }

    /** Encola imágenes desde [media.imageUrls] (o posterUrl si no hay lista). */
    fun enqueueImages(
        platformName: String,
        platformDisplayName: String,
        media: DownloadMedia,
        imageUrls: List<String> = media.imageUrls.ifEmpty { listOfNotNull(media.posterUrl) },
        onDownloadStarted: (Platform, DownloadSource, DownloadLabelSpec, DownloadPreview, String) -> Unit,
        onError: (String) -> Unit = {}
    ): Boolean {
        val urls = imageUrls.distinct().filter { it.isNotBlank() }
        if (urls.isEmpty()) {
            onError(context.getString(R.string.toast_no_media))
            return false
        }

        val platform = Platform.from(platformName)
        val allowedHosts = AllowedHosts.forPlatform(platform)
        val timestamp = System.currentTimeMillis()
        val spec = DownloadLabelSpec.Images(urls.size)
        val technical = spec.technicalLabel()
        val preview = buildDownloadPreview(media, DownloadFormat.IMAGE, urls.first())
        val ids = mutableListOf<Long>()

        urls.forEachIndexed { index, imageUrl ->
            DownloadLauncher.enqueue(
                context,
                imageUrl,
                mediaFileName(platform, DownloadFormat.IMAGE, imageExtensionFromUrl(imageUrl), timestamp, index + 1),
                context.getString(R.string.download_description_image, index + 1, urls.size),
                allowedHosts
            ).onSuccess { ids += it }.onFailure { e ->
                onError(e.message ?: context.getString(R.string.toast_download_start_failed))
                return false
            }
        }

        if (ids.isNotEmpty()) {
            onDownloadStarted(
                platform,
                DownloadSource.System(ids),
                spec,
                preview,
                technical
            )
        }
        return true
    }

    /** Encola el track de audio de [media.mp3Url]. */
    fun enqueueAudio(
        platformName: String,
        platformDisplayName: String,
        media: DownloadMedia,
        onDownloadStarted: (Platform, DownloadSource, DownloadLabelSpec, DownloadPreview, String) -> Unit,
        onError: (String) -> Unit = {}
    ): Boolean {
        val mp3Url = media.mp3Url ?: return false
        val platform = Platform.from(platformName)
        val allowedHosts = AllowedHosts.forPlatform(platform)
        val spec = DownloadLabelSpec.Audio
        val technical = spec.technicalLabel()
        val description = context.getString(
            R.string.download_description_audio,
            media.audioExtension.ifBlank { "mp3" }.uppercase(),
            platform.displayName
        )
        val preview = buildDownloadPreview(media, DownloadFormat.AUDIO)

        DownloadLauncher.enqueue(
            context,
            mp3Url,
            mediaFileName(platform, DownloadFormat.AUDIO, media.audioExtension, System.currentTimeMillis()),
            description,
            allowedHosts
        ).onSuccess { id ->
            onDownloadStarted(
                platform,
                DownloadSource.System(listOf(id)),
                spec,
                preview,
                technical
            )
        }.onFailure { e ->
            onError(e.message ?: context.getString(R.string.toast_download_start_failed))
            return false
        }
        return true
    }
}
