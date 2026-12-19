package io.github.ricker72.clipvault.ui.share

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.AppSettings
import io.github.ricker72.clipvault.data.DownloadMedia
import io.github.ricker72.clipvault.data.DownloadRegistry
import io.github.ricker72.clipvault.data.ExternalFallbackPolicy
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.PlatformResolverRegistry
import io.github.ricker72.clipvault.data.QuickEnqueueUseCase
import io.github.ricker72.clipvault.data.ResolveEngine
import io.github.ricker72.clipvault.data.ResolveOutcome
import io.github.ricker72.clipvault.data.ResolverChain
import io.github.ricker72.clipvault.data.SettingsRepository
import io.github.ricker72.clipvault.data.downloadRecord
import io.github.ricker72.clipvault.data.detectPlatform
import io.github.ricker72.clipvault.data.FacebookUrlNormalizer
import io.github.ricker72.clipvault.data.TikTokUrlNormalizer
import io.github.ricker72.clipvault.ui.share.extractShareLink

/**
 * Estados del flujo de descarga rápida desde el Share Sheet.
 */
sealed class ShareSheetUiState {
    object Validating : ShareSheetUiState()
    object Resolving : ShareSheetUiState()
    data class Ready(val media: DownloadMedia, val platform: Platform) : ShareSheetUiState()
    object NeedsExternalConsent : ShareSheetUiState()
    data class Enqueued(val message: String) : ShareSheetUiState()
    data class Error(val message: String) : ShareSheetUiState()
}

/**
 * ViewModel del Share Sheet. Resuelve el enlace compartido usando el motor propio
 * de la app con yt-dlp como respaldo, y opcionalmente encola la descarga
 * automáticamente según la preferencia del usuario.
 *
 * La resolución ya no se dispara automáticamente al crear el ViewModel (eliminado
 * el `init { resolve() }` falso que dejaba al sheet girando para siempre). Se
 * dispara desde [onRawText] cuando la actividad entrega el texto compartido, y
 * [onExternalConsent] reintenta con el enlace y plataforma guardados.
 */
internal class ShareDownloadViewModel(
    private val context: Context,
    private val registry: PlatformResolverRegistry,
    private val settings: AppSettings
) : ViewModel() {

    companion object {
        private const val TAG = "ShareDownloadViewModel"
    }

    private val _uiState = MutableStateFlow<ShareSheetUiState>(ShareSheetUiState.Validating)
    val uiState: StateFlow<ShareSheetUiState> = _uiState.asStateFlow()

    var autoCompressEnabled: Boolean = settings.shareSheetAutoCompressDefault

    /** Último enlace y plataforma detectados, para re-resolver tras el consentimiento. */
    private var lastLink: String? = null
    private var lastPlatform: Platform? = null

    fun onRawText(rawText: String) {
        Log.d(TAG, "onRawText called with: ${rawText.take(100)}")
        viewModelScope.launch {
            Log.d(TAG, "Starting resolution coroutine")
            val link = extractShareLink(rawText) ?: run {
                Log.w(TAG, "extractShareLink returned null for: $rawText")
                _uiState.value = ShareSheetUiState.Error(context.getString(R.string.share_invalid_url))
                return@launch
            }
            Log.d(TAG, "Extracted link: $link")
            val platform = detectPlatform(link) ?: run {
                Log.w(TAG, "detectPlatform returned null for: $link")
                _uiState.value = ShareSheetUiState.Error(context.getString(R.string.toast_link_error))
                return@launch
            }
            Log.d(TAG, "Detected platform: $platform")

            // Normalize Facebook and TikTok share URLs before resolution
            val normalizedLink = when (platform) {
                Platform.FACEBOOK -> FacebookUrlNormalizer.normalize(link)
                Platform.TIKTOK -> TikTokUrlNormalizer.normalize(link)
                else -> link
            }

            if (normalizedLink != link) {
                Log.d(TAG, "Normalized: $link -> $normalizedLink")
            } else {
                Log.d(TAG, "No normalization needed for: $link")
            }

            lastLink = normalizedLink
            lastPlatform = platform
            resolveLink(normalizedLink, platform, allowExternal = false)
        }
    }

    fun onExternalConsent(allow: Boolean) {
        if (!allow) {
            _uiState.value = ShareSheetUiState.Error(context.getString(R.string.toast_link_error))
            return
        }
        val link = lastLink
        val platform = lastPlatform
        if (link == null || platform == null) {
            _uiState.value = ShareSheetUiState.Error(context.getString(R.string.toast_link_error))
            return
        }
        resolveLink(link, platform, allowExternal = true)
    }

    private fun resolveLink(
        link: String,
        platform: Platform,
        allowExternal: Boolean
    ) {
        Log.d(TAG, "resolveLink: link=$link, platform=$platform, allowExternal=$allowExternal")
        viewModelScope.launch {
            try {
                Log.d(TAG, "Setting state to Resolving")
                _uiState.value = ShareSheetUiState.Resolving
                val chain = registry.chain(platform)
                Log.d(TAG, "Resolver chain created, starting resolution")
                val outcome = if (allowExternal) {
                    chain.resolveExternal(link)
                } else {
                    chain.resolve(link, settings.externalFallback)
                }
                Log.d(TAG, "Resolution outcome: $outcome")
                when (outcome) {
                    is ResolveOutcome.Success -> {
                        Log.d(TAG, "Success: media=${outcome.media}, engine=${outcome.engine}")
                        _uiState.value = ShareSheetUiState.Ready(outcome.media, platform)
                    }
                    ResolveOutcome.FallbackAvailable -> {
                        Log.d(TAG, "FallbackAvailable")
                        _uiState.value = ShareSheetUiState.NeedsExternalConsent
                    }
                    is ResolveOutcome.Failed -> {
                        Log.w(TAG, "Failed: ${outcome.error.message}")
                        _uiState.value = ShareSheetUiState.Error(outcome.error.message ?: "Error al resolver")
                    }
                }
            } catch (e: CancellationException) {
                Log.d(TAG, "Resolution cancelled")
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Resolution exception", e)
                _uiState.value = ShareSheetUiState.Error(e.message ?: "Error inesperado")
            }
        }
    }

    fun onQuickDownload(format: String) {
        val currentState = _uiState.value
        val media = when (currentState) {
            is ShareSheetUiState.Ready -> currentState.media
            else -> return
        }

        val useCase = QuickEnqueueUseCase(context)

        viewModelScope.launch(Dispatchers.IO) {
          when (format) {
            "best_video" -> {
                val bestQuality = media.videoQualities.maxByOrNull { it.height }
                if (bestQuality == null) {
                    _uiState.value = ShareSheetUiState.Error("No hay calidades de video disponibles")
                    return@launch
                }
                val started = useCase.enqueueVideoPrivate(
                    platformName = currentState.platform.name,
                    quality = bestQuality,
                    media = media,
                    onDownloadStarted = { platform, source, spec, preview, label ->
                        DownloadRegistry.add(
                            context,
                            downloadRecord(
                                platform = platform,
                                source = source,
                                label = label,
                                preview = preview,
                                labelSpec = spec
                            )
                        )
                    },
                    onError = { _uiState.value = ShareSheetUiState.Error(it) }
                )
                if (started) {
                    _uiState.value = ShareSheetUiState.Enqueued(context.getString(R.string.share_enqueued_toast))
                }
            }
            "best_audio" -> {
                if (!media.hasAudio) {
                    _uiState.value = ShareSheetUiState.Error("No hay audio disponible")
                    return@launch
                }
                val started = useCase.enqueueAudioPrivate(
                    platformName = currentState.platform.name,
                    media = media,
                    onDownloadStarted = { platform, source, spec, preview, label ->
                        DownloadRegistry.add(
                            context,
                            downloadRecord(
                                platform = platform,
                                source = source,
                                label = label,
                                preview = preview,
                                labelSpec = spec
                            )
                        )
                    },
                    onError = { _uiState.value = ShareSheetUiState.Error(it) }
                )
                if (started) {
                    _uiState.value = ShareSheetUiState.Enqueued(context.getString(R.string.share_enqueued_toast))
                }
            }
            else -> {
                _uiState.value = ShareSheetUiState.Error("Formato no soportado")
                return@launch
            }
          }
        }
    }

    fun onQuickDownloadImages(imageUrls: List<String>) {
        val currentState = _uiState.value as? ShareSheetUiState.Ready ?: return
        val selected = imageUrls.distinct().filter { it.isNotBlank() }
        if (selected.isEmpty()) return

        val useCase = QuickEnqueueUseCase(context)
        viewModelScope.launch(Dispatchers.IO) {
            val started = useCase.enqueueImagesPrivate(
                platformName = currentState.platform.name,
                media = currentState.media,
                imageUrls = selected,
                onDownloadStarted = { platform, source, spec, preview, label ->
                    DownloadRegistry.add(
                        context,
                        downloadRecord(
                            platform = platform,
                            source = source,
                            label = label,
                            preview = preview,
                            labelSpec = spec
                        )
                    )
                },
                onAdditionalDownloadStarted = { platform, source, spec, preview, label ->
                    DownloadRegistry.add(
                        context,
                        downloadRecord(
                            platform = platform,
                            source = source,
                            label = label,
                            preview = preview,
                            labelSpec = spec
                        )
                    )
                },
                onError = { _uiState.value = ShareSheetUiState.Error(it) }
            )
            if (started) {
                _uiState.value = ShareSheetUiState.Enqueued(
                    context.getString(R.string.share_enqueued_toast)
                )
            }
        }
    }

    fun toggleAutoCompress(enabled: Boolean) {
        autoCompressEnabled = enabled
        SettingsRepository.setShareSheetAutoCompressDefault(context, enabled)
    }
}
