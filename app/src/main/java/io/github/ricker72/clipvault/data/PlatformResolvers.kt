package io.github.ricker72.clipvault.data

import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
import java.io.IOException
import kotlinx.coroutines.CancellationException

/** Contrato común: recibe una URL ya validada y devuelve medios descargables. */
internal interface PlatformResolver {
    suspend fun resolve(url: String): DownloadMedia
}

/** Motor que resolvió el enlace: el método propio de la app o el servicio externo. */
internal enum class ResolveEngine {
    /** El método propio de la app (página pública de la plataforma). */
    OWN,
    /** Servicio externo (ssstik.io / fdownloader.net), solo con consentimiento. */
    EXTERNAL
}

/** Resultado de intentar el método propio con la política de respaldo vigente. */
internal sealed interface ResolveOutcome {
    data class Success(val media: DownloadMedia, val engine: ResolveEngine) : ResolveOutcome

    /** El propio falló y hay servicio externo, pero falta autorización. */
    data object FallbackAvailable : ResolveOutcome

    data class Failed(val error: Throwable) : ResolveOutcome
}

internal val DownloadMedia.isUsable: Boolean
    get() = hasVideo || hasImages || hasAudio

/**
 * Encadena el método propio de la app con el servicio externo. El respaldo
 * externo nunca se ejecuta sin que la política lo permita: `ASK` devuelve
 * [ResolveOutcome.FallbackAvailable] para que la interfaz pida autorización.
 */
internal class ResolverChain(
    val platform: Platform,
    private val own: PlatformResolver,
    private val external: PlatformResolver?
) {
    val hasExternalFallback: Boolean get() = external != null

    suspend fun resolve(
        url: String,
        policy: ExternalFallbackPolicy = ExternalFallbackPolicy.ASK
    ): ResolveOutcome {
        val ownResult = attempt(own, url)
        if (ownResult is Attempt.Ok) {
            return ResolveOutcome.Success(ownResult.media, ResolveEngine.OWN)
        }
        val ownError = (ownResult as Attempt.Error).cause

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

    /** Ejecuta el servicio externo aunque la política sea `ASK` (autorización explícita). */
    suspend fun resolveExternal(url: String): ResolveOutcome =
        when (val externalResult = attempt(external, url)) {
            is Attempt.Ok -> ResolveOutcome.Success(externalResult.media, ResolveEngine.EXTERNAL)
            is Attempt.Error -> ResolveOutcome.Failed(externalResult.cause)
        }

    private suspend fun attempt(resolver: PlatformResolver?, url: String): Attempt {
        if (resolver == null) {
            return Attempt.Error(localizedException(R.string.error_no_external_method))
        }
        return try {
            val media = resolver.resolve(url)
            if (media.isUsable) {
                Attempt.Ok(media)
            } else {
                Attempt.Error(localizedException(R.string.error_no_downloadable_media))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Attempt.Error(error)
        }
    }

    private sealed interface Attempt {
        data class Ok(val media: DownloadMedia) : Attempt
        data class Error(val cause: Exception) : Attempt
    }
}

/**
 * Registro de resolvedores por plataforma: el método propio de la app primero
 * (YouTube se consulta directamente), y el servicio externo
 * (ssstik.io para TikTok, fdownloader.net para Facebook) solo como respaldo
 * con consentimiento del usuario.
 */
internal class PlatformResolverRegistry(
    private val youtube: YouTubeResolver = YouTubeResolver(),
    private val tiktokOwn: PlatformResolver = TikTokNativeResolver(),
    private val tiktokExternal: PlatformResolver = SsstikRepository,
    private val facebookOwn: PlatformResolver = FacebookNativeResolver(),
    private val facebookExternal: PlatformResolver = FacebookResolver()
) {
    fun primary(platform: Platform): PlatformResolver = when (platform) {
        Platform.TIKTOK -> tiktokOwn
        Platform.YOUTUBE -> youtube
        Platform.FACEBOOK -> facebookOwn
    }

    /** Servicio externo de respaldo; nulo para YouTube (no lo usa). */
    fun external(platform: Platform): PlatformResolver? = when (platform) {
        Platform.TIKTOK -> tiktokExternal
        Platform.FACEBOOK -> facebookExternal
        Platform.YOUTUBE -> null
    }

    fun chain(platform: Platform): ResolverChain =
        ResolverChain(platform, primary(platform), external(platform))
}
