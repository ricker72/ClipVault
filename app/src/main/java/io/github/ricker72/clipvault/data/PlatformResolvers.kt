package io.github.ricker72.clipvault.data

import android.util.Log
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.facebook.FacebookResolver
import kotlinx.coroutines.CancellationException

/** Contrato común: recibe una URL ya validada y devuelve medios descargables. */
internal interface PlatformResolver {
    suspend fun resolve(url: String): DownloadMedia
}

/** Motor que resolvió el enlace. */
internal enum class ResolveEngine {
    /** Método propio de la app (página pública de la plataforma). */
    OWN,
    /** NewPipeExtractor (rápido, sin proceso Python). */
    NEWPIPE,
    /** yt-dlp (universal, con auto-actualización en caliente). */
    YTDLP,
    /** Servicio externo de respaldo (yt-dlp u otro con consentimiento). */
    EXTERNAL
}

/** Resultado de intentar la cadena de resolvedores. */
internal sealed interface ResolveOutcome {
    data class Success(val media: DownloadMedia, val engine: ResolveEngine) : ResolveOutcome

    /** La cadena falló y hay respaldo externo, pero falta autorización del usuario. */
    data object FallbackAvailable : ResolveOutcome

    data class Failed(val error: Throwable) : ResolveOutcome
}

internal val DownloadMedia.isUsable: Boolean
    get() = hasVideo || hasImages || hasAudio

/**
 * Encadena múltiples resolvedores en orden de prioridad:
 * 1. NewPipeMediaResolver (rápido, sin Python)
 * 2. Resolvedor propio de la plataforma (OWN)
 * 3. YtDlpMediaResolver (universal, auto-update)
 * 4. Resolvedor externo con política de consentimiento (ASK/ALLOW/DENY)
 */
internal class ResolverChain(
    val platform: Platform,
    private val newPipe: PlatformResolver?,
    private val own: PlatformResolver,
    private val ytDlp: PlatformResolver?,
    private val external: PlatformResolver?,
    private val updater: YtDlpUpdater?
) {
    val hasExternalFallback: Boolean get() = external != null

    suspend fun resolve(
        url: String,
        policy: ExternalFallbackPolicy = ExternalFallbackPolicy.ASK
    ): ResolveOutcome {
        // 1. NewPipeExtractor (rápido, sin Python)
        newPipe?.let { np ->
            val result = attempt(np, url)
            if (result is Attempt.Ok) {
                return ResolveOutcome.Success(result.media, ResolveEngine.NEWPIPE)
            }
        }

        // 2. Resolvedor propio de la plataforma (OWN)
        val ownResult = attempt(own, url)
        if (ownResult is Attempt.Ok) {
            return ResolveOutcome.Success(ownResult.media, ResolveEngine.OWN)
        }
        val ownError = (ownResult as Attempt.Error).cause

        // 3. yt-dlp con auto-actualización ante fallo de extractor
        ytDlp?.let { ytdl ->
            val ytdlResult = attempt(ytdl, url)
            if (ytdlResult is Attempt.Ok) {
                return ResolveOutcome.Success(ytdlResult.media, ResolveEngine.YTDLP)
            }
            // Fallo de extractor: forzar actualización y reintentar una vez
            val ytdlError = (ytdlResult as Attempt.Error).cause
            if (isExtractorError(ytdlError)) {
                val updated = updater?.forceUpdateIfNeeded() ?: false
                if (updated) {
                    val retry = attempt(ytdl, url)
                    if (retry is Attempt.Ok) {
                        return ResolveOutcome.Success(retry.media, ResolveEngine.YTDLP)
                    }
                }
            }
        }

        // 4. Resolvedor externo con política de consentimiento
        if (external == null || policy == ExternalFallbackPolicy.DENY) {
            return ResolveOutcome.Failed(ownError)
        }
        if (policy == ExternalFallbackPolicy.ALLOW) {
            return when (val externalResult = attempt(external, url)) {
                is Attempt.Ok -> ResolveOutcome.Success(externalResult.media, ResolveEngine.EXTERNAL)
                is Attempt.Error -> ResolveOutcome.Failed(externalResult.cause)
            }
        }
        return ResolveOutcome.FallbackAvailable
    }

    /** Ejecuta el resolvedor externo aunque la política sea ASK (autorización explícita). */
    suspend fun resolveExternal(url: String): ResolveOutcome {
        ytDlp?.let { ytdl ->
            val result = attempt(ytdl, url)
            if (result is Attempt.Ok) {
                return ResolveOutcome.Success(result.media, ResolveEngine.YTDLP)
            }
        }
        return when (val externalResult = attempt(external, url)) {
            is Attempt.Ok -> ResolveOutcome.Success(externalResult.media, ResolveEngine.EXTERNAL)
            is Attempt.Error -> ResolveOutcome.Failed(externalResult.cause)
        }
    }

    private suspend fun attempt(resolver: PlatformResolver?, url: String): Attempt {
        if (resolver == null) {
            return Attempt.Error(localizedException(R.string.error_no_external_method))
        }
        val resolverName = resolver::class.simpleName
        val urlHost = runCatching { java.net.URI(url).host }.getOrNull() ?: "unknown"
        return try {
            val media = resolver.resolve(url)
            if (media.isUsable) {
                Attempt.Ok(media)
            } else {
                Log.w("ResolverChain", "Resolver $resolverName returned no usable media for $urlHost")
                Attempt.Error(localizedException(R.string.error_no_downloadable_media))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Log.w("ResolverChain", "Resolver $resolverName failed for $urlHost: ${error::class.simpleName}: ${error.message}")
            Attempt.Error(error)
        }
    }

    /** Detecta errores de extractor que podrían resolverse con una actualización de yt-dlp. */
    private fun isExtractorError(error: Throwable): Boolean {
        val msg = error.message?.lowercase() ?: ""
        return msg.contains("unsupported url") ||
            msg.contains("403") ||
            msg.contains("sign in") ||
            msg.contains("extractor") ||
            msg.contains("signature")
    }

    private sealed interface Attempt {
        data class Ok(val media: DownloadMedia) : Attempt
        data class Error(val cause: Exception) : Attempt
    }
}

/**
 * Registro de resolvedores por plataforma.
 *
 * Cadena: NewPipeExtractor → Own → yt-dlp → External (con consentimiento).
 *
 * `updater` se inyecta desde App.onCreate() para tener acceso al Context.
 */
internal class PlatformResolverRegistry(
    private val youtube: YouTubeResolver = YouTubeResolver(),
    private val tiktokOwn: PlatformResolver = TikTokNativeResolver(),
    private val facebookOwn: PlatformResolver = FacebookResolver(),
    private val newPipe: PlatformResolver? = null,
    private val ytDlp: PlatformResolver? = null,
    private val tiktokExternal: PlatformResolver? = null,
    private val facebookExternal: PlatformResolver? = null,
    private var updater: YtDlpUpdater? = null
) {
    fun primary(platform: Platform): PlatformResolver = when (platform) {
        Platform.TIKTOK -> tiktokOwn
        Platform.YOUTUBE -> youtube
        Platform.FACEBOOK -> facebookOwn
    }

    /** yt-dlp como respaldo universal para TikTok y Facebook. */
    fun external(platform: Platform): PlatformResolver? = when (platform) {
        Platform.TIKTOK -> tiktokExternal
        Platform.FACEBOOK -> facebookExternal
        Platform.YOUTUBE -> null
    }

    fun chain(platform: Platform): ResolverChain = ResolverChain(
        platform = platform,
        // NewPipe solo aplica a YouTube (C3); para TikTok/Facebook es null.
        newPipe = newPipeFor(platform, newPipe),
        own = primary(platform),
        ytDlp = ytDlp ?: YtDlpMediaResolver(updater),
        external = external(platform),
        updater = updater
    )

    /** Establece el actualizador de yt-dlp (llamado desde App.onCreate). */
    fun setUpdater(updater: YtDlpUpdater) {
        this.updater = updater
    }
}

/**
 * NewPipe solo se aplica a YouTube; para TikTok y Facebook devuelve null.
 * Función pura para poder probarla sin instancia de registro.
 */
internal fun newPipeFor(platform: Platform, newPipe: PlatformResolver?): PlatformResolver? =
    newPipe?.takeIf { platform == Platform.YOUTUBE }
