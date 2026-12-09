package io.github.ricker72.clipvault.ui.share

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import android.content.Context
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.AppSettings
import io.github.ricker72.clipvault.data.DownloadMedia
import io.github.ricker72.clipvault.data.ExternalFallbackPolicy
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.PlatformResolverRegistry
import io.github.ricker72.clipvault.data.QuickEnqueueUseCase
import io.github.ricker72.clipvault.data.ResolveEngine
import io.github.ricker72.clipvault.data.ResolveOutcome
import io.github.ricker72.clipvault.data.ResolverChain
import io.github.ricker72.clipvault.data.SettingsRepository
import io.github.ricker72.clipvault.data.detectPlatform
import io.github.ricker72.clipvault.data.extractSingleUrl
import io.github.ricker72.clipvault.data.extractTikTokUrl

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
 */
internal class ShareDownloadViewModel(
    private val context: Context,
    private val registry: PlatformResolverRegistry,
    private val settings: AppSettings
) : ViewModel() {

    private val _uiState = MutableStateFlow<ShareSheetUiState>(ShareSheetUiState.Validating)
    val uiState: StateFlow<ShareSheetUiState> = _uiState.asStateFlow()

    var autoCompressEnabled: Boolean = settings.shareSheetAutoCompressDefault

    init {
        viewModelScope.launch {
            resolve()
        }
    }

    private fun resolve() {
        _uiState.value = ShareSheetUiState.Resolving
    }

    fun onRawText(rawText: String) {
        viewModelScope.launch {
            try {
                _uiState.value = ShareSheetUiState.Resolving

                val link = extractLink(rawText) ?: return@launch
                val detected = detectPlatform(link) ?: return@launch

                val chain = registry.chain(detected)
                val outcome = chain.resolve(link, settings.externalFallback)

                when (outcome) {
                    is ResolveOutcome.Success -> {
                        _uiState.value = ShareSheetUiState.Ready(outcome.media, detected)
                    }
                    ResolveOutcome.FallbackAvailable -> {
                        if (settings.externalFallback == ExternalFallbackPolicy.ASK) {
                            _uiState.value = ShareSheetUiState.NeedsExternalConsent
                        } else {
                            val externalOutcome = chain.resolveExternal(link)
                            when (externalOutcome) {
                                is ResolveOutcome.Success -> {
                                    _uiState.value = ShareSheetUiState.Ready(externalOutcome.media, detected)
                                }
                                is ResolveOutcome.Failed -> {
                                    _uiState.value = ShareSheetUiState.Error(externalOutcome.error.message ?: "Error al resolver")
                                }
                                ResolveOutcome.FallbackAvailable -> {
                                    _uiState.value = ShareSheetUiState.Error("Error al resolver con yt-dlp")
                                }
                            }
                        }
                    }
                    is ResolveOutcome.Failed -> {
                        _uiState.value = ShareSheetUiState.Error(outcome.error.message ?: "Error al resolver")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.value = ShareSheetUiState.Error(e.message ?: "Error inesperado")
            }
        }
    }

    fun onExternalConsent(allow: Boolean) {
        if (!allow) {
            _uiState.value = ShareSheetUiState.Error(context.getString(R.string.toast_link_error))
            return
        }
        viewModelScope.launch {
            _uiState.value = ShareSheetUiState.Resolving
        }
    }

    fun onQuickDownload(format: String) {
        val currentState = _uiState.value
        val media = when (currentState) {
            is ShareSheetUiState.Ready -> currentState.media
            else -> return
        }

        val useCase = QuickEnqueueUseCase(context)

        val useCompress = settings.externalFallback == ExternalFallbackPolicy.ALLOW && autoCompressEnabled

        when (format) {
            "best_video" -> {
                val bestQuality = media.videoQualities.maxByOrNull { it.height }
                if (bestQuality == null) {
                    _uiState.value = ShareSheetUiState.Error("No hay calidades de video disponibles")
                    return
                }
                useCase.enqueueVideo(
                    platformName = currentState.platform.name,
                    platformDisplayName = currentState.platform.displayName,
                    quality = bestQuality,
                    media = media,
                    onDownloadStarted = { _, _, _, _, _ -> },
                    onError = { _uiState.value = ShareSheetUiState.Error(it) }
                )
            }
            "best_audio" -> {
                if (!media.hasAudio) {
                    _uiState.value = ShareSheetUiState.Error("No hay audio disponible")
                    return
                }
                useCase.enqueueAudio(
                    platformName = currentState.platform.name,
                    platformDisplayName = currentState.platform.displayName,
                    media = media,
                    onDownloadStarted = { _, _, _, _, _ -> },
                    onError = { _uiState.value = ShareSheetUiState.Error(it) }
                )
            }
            else -> {
                _uiState.value = ShareSheetUiState.Error("Formato no soportado")
                return
            }
        }

        _uiState.value = ShareSheetUiState.Enqueued(context.getString(R.string.share_enqueued_toast))
    }

    fun toggleAutoCompress(enabled: Boolean) {
        autoCompressEnabled = enabled
        SettingsRepository.setShareSheetAutoCompressDefault(context, enabled)
    }

    private fun extractLink(rawText: String): String? {
        return extractSingleUrl(rawText)
            ?: extractTikTokUrl(rawText)
    }
}
