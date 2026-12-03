package io.github.ricker72.clipvault.data

import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
import java.io.IOException
import kotlinx.coroutines.CancellationException

/** Contrato común: recibe una URL ya validada y devuelve medios descargables. */
internal interface PlatformResolver {
    suspend fun resolve(url: String): DownloadMedia
}

/** Motor que resolvió el enlace: el método principal o el propio de la app. */
internal enum class ResolveEngine {
    PRIMARY,
    NATIVE
}

/** Resultado de intentar el método principal con la política de respaldo vigente. */
internal sealed interface ResolveOutcome {
    data class Success(val media: DownloadMedia, val engine: ResolveEngine) : ResolveOutcome

    /** El principal falló y hay método propio, pero falta autorización. */
    data object FallbackAvailable : ResolveOutcome

    data class Failed(val error: Throwable) : ResolveOutcome
}

internal val DownloadMedia.isUsable: Boolean
    get() = hasVideo || hasImages || hasAudio

/**
 * Encadena el método principal con el propio de la app. El respaldo nunca se
 * ejecuta sin que la política lo permita: `ASK` devuelve [ResolveOutcome.FallbackAvailable]
 * para que la interfaz pida autorización.
 */
internal class ResolverChain(
    val platform: Platform,
    private val primary: PlatformResolver,
    private val native: PlatformResolver?
) {
    val hasNativeFallback: Boolean get() = native != null

    suspend fun resolve(
        url: String,
        policy: NativeFallbackPolicy = NativeFallbackPolicy.ASK
    ): ResolveOutcome {
        val primaryResult = attempt(primary, url)
        if (primaryResult is Attempt.Ok) {
            return ResolveOutcome.Success(primaryResult.media, ResolveEngine.PRIMARY)
        }
        val primaryError = (primaryResult as Attempt.Error).cause

        if (native == null || policy == NativeFallbackPolicy.DENY) {
            return ResolveOutcome.Failed(primaryError)
        }
        if (policy == NativeFallbackPolicy.ALLOW) {
            return when (val nativeResult = attempt(native, url)) {
                is Attempt.Ok -> ResolveOutcome.Success(nativeResult.media, ResolveEngine.NATIVE)
                is Attempt.Error -> ResolveOutcome.Failed(nativeResult.cause)
            }
        }
        return ResolveOutcome.FallbackAvailable
    }

    /** Ejecuta el método propio aunque la política sea `ASK` (autorización explícita). */
    suspend fun resolveNative(url: String): ResolveOutcome =
        when (val nativeResult = attempt(native, url)) {
            is Attempt.Ok -> ResolveOutcome.Success(nativeResult.media, ResolveEngine.NATIVE)
            is Attempt.Error -> ResolveOutcome.Failed(nativeResult.cause)
        }

    private suspend fun attempt(resolver: PlatformResolver?, url: String): Attempt {
        if (resolver == null) {
            return Attempt.Error(localizedException(R.string.error_no_native_method))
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
 * Registro de resolvedores por plataforma: el principal (servicio público o
 * YouTube nativo) y el propio, que sólo se usa como respaldo autorizado.
 */
internal class PlatformResolverRegistry(
    private val youtube: YouTubeResolver = YouTubeResolver(),
    private val facebook: FacebookResolver = FacebookResolver(),
    private val tiktok: PlatformResolver = SsstikRepository,
    private val tiktokNative: PlatformResolver = TikTokNativeResolver(),
    private val facebookNative: PlatformResolver = FacebookNativeResolver()
) {
    fun primary(platform: Platform): PlatformResolver = when (platform) {
        Platform.TIKTOK -> tiktok
        Platform.YOUTUBE -> youtube
        Platform.FACEBOOK -> facebook
    }

    /** YouTube ya resuelve de forma nativa; TikTok y Facebook tienen respaldo propio. */
    fun native(platform: Platform): PlatformResolver? = when (platform) {
        Platform.TIKTOK -> tiktokNative
        Platform.FACEBOOK -> facebookNative
        Platform.YOUTUBE -> null
    }

    fun chain(platform: Platform): ResolverChain =
        ResolverChain(platform, primary(platform), native(platform))
}
