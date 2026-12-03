package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.ExternalFallbackPolicy
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.PlatformResolverRegistry
import io.github.ricker72.clipvault.data.ResolveEngine
import io.github.ricker72.clipvault.data.ResolveOutcome
import io.github.ricker72.clipvault.data.isUsable
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Smoke test de red real contra vídeos públicos.
 *
 * No se ejecuta en el CI normal: requiere la propiedad de Gradle `clipvault.smoke=true`
 * (por ejemplo, `./gradlew testDebugUnitTest --tests "*SmokeTest*" -Pclipvault.smoke=true`).
 * Los servicios de terceros (ssstik.io / fdownloader.net) cambian su HTML y sus tokens
 * sin aviso, por lo que este test es frágil por diseño: solo sirve como alarma temprana
 * ejecutada manualmente cada noche, no como puerta de fusione.
 */
class SmokeTest {

    private val run = System.getProperty("clipvault.smoke", "false") == "true"

    private fun <T> whenSmoke(block: () -> T): T {
        assumeTrue(
            "Smoke test de red real desactivado. Ejecuta con CLIPVAULT_SMOKE=true.",
            run
        )
        return block()
    }

    @Test
    fun youtubeResuelveMediosPublicosEnRedReal() = whenSmoke {
        val registry = PlatformResolverRegistry()
        val outcome = runBlocking {
            registry.chain(Platform.YOUTUBE).resolve(
                "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                ExternalFallbackPolicy.DENY
            )
        }
        val media = (outcome as? ResolveOutcome.Success)?.media
            ?: error("YouTube no resolvió medios: $outcome")
        val usable = media.hasVideo or media.hasAudio
        assertTrue("YouTube sin medios descargables: $media", usable)
        assertEquals(ResolveEngine.OWN, outcome.engine)
    }

    @Test
    fun tiktokResuelveMediosPublicosEnRedReal() = whenSmoke {
        // Reemplaza por un enlace público de TikTok verificado y estable antes de activar.
        val url = System.getProperty("clipvault.smoke.tiktok", "")
        if (url.isBlank()) return@whenSmoke
        val registry = PlatformResolverRegistry()
        val outcome = runBlocking {
            registry.chain(Platform.TIKTOK).resolve(url, ExternalFallbackPolicy.ASK)
        }
        val media = (outcome as? ResolveOutcome.Success)?.media
            ?: error("TikTok no resolvió (ni siquiera con fallback): $outcome")
        assertTrue("TikTok sin medios descargables: $media", media.isUsable)
    }

    @Test
    fun facebookResuelveMediosPublicosEnRedReal() = whenSmoke {
        // Reemplaza por un enlace público de Facebook verificado y estable antes de activar.
        val url = System.getProperty("clipvault.smoke.facebook", "")
        if (url.isBlank()) return@whenSmoke
        val registry = PlatformResolverRegistry()
        val outcome = runBlocking {
            registry.chain(Platform.FACEBOOK).resolve(url, ExternalFallbackPolicy.ASK)
        }
        val media = (outcome as? ResolveOutcome.Success)?.media
            ?: error("Facebook no resolvió (ni siquiera con fallback): $outcome")
        assertTrue("Facebook sin medios descargables: $media", media.isUsable)
    }
}
