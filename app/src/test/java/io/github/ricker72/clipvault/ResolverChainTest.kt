package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.DownloadMedia
import io.github.ricker72.clipvault.data.NativeFallbackPolicy
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.PlatformResolver
import io.github.ricker72.clipvault.data.ResolveEngine
import io.github.ricker72.clipvault.data.ResolveOutcome
import io.github.ricker72.clipvault.data.ResolverChain
import io.github.ricker72.clipvault.data.VerificationRequiredException
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private val sampleMedia = DownloadMedia(videoUrl = "https://cdn.example.test/video.mp4")

private class FakeResolver(
    private val block: suspend (String) -> DownloadMedia
) : PlatformResolver {
    var calls = 0
        private set

    override suspend fun resolve(url: String): DownloadMedia {
        calls++
        return block(url)
    }
}

class ResolverChainTest {

    @Test
    fun elPrincipalGanadorNoTocaElMetodoPropio() = runBlocking {
        val primary = FakeResolver { sampleMedia }
        val native = FakeResolver { throw IOException("no deberia ejecutarse") }
        val chain = ResolverChain(Platform.TIKTOK, primary, native)

        val outcome = chain.resolve("https://www.tiktok.com/@a/video/1", NativeFallbackPolicy.ASK)

        assertEquals(ResolveOutcome.Success(sampleMedia, ResolveEngine.PRIMARY), outcome)
        assertEquals(0, native.calls)
    }

    @Test
    fun conPreguntarNoEjecutaElPropioHastaTenerAutorizacion() = runBlocking {
        val primary = FakeResolver { throw IOException("servicio caido") }
        val native = FakeResolver { sampleMedia }
        val chain = ResolverChain(Platform.TIKTOK, primary, native)

        val outcome = chain.resolve("https://www.tiktok.com/@a/video/1", NativeFallbackPolicy.ASK)

        assertTrue(outcome is ResolveOutcome.FallbackAvailable)
        assertEquals(0, native.calls)
    }

    @Test
    fun conPermitirEjecutaElPropioSinPreguntar() = runBlocking {
        val primary = FakeResolver { throw IOException("servicio caido") }
        val native = FakeResolver { sampleMedia }
        val chain = ResolverChain(Platform.TIKTOK, primary, native)

        val outcome = chain.resolve("https://www.tiktok.com/@a/video/1", NativeFallbackPolicy.ALLOW)

        assertEquals(ResolveOutcome.Success(sampleMedia, ResolveEngine.NATIVE), outcome)
        assertEquals(1, native.calls)
    }

    @Test
    fun conDenegarNoEjecutaElPropio() = runBlocking {
        val primary = FakeResolver { throw IOException("servicio caido") }
        val native = FakeResolver { sampleMedia }
        val chain = ResolverChain(Platform.TIKTOK, primary, native)

        val outcome = chain.resolve("https://www.tiktok.com/@a/video/1", NativeFallbackPolicy.DENY)

        assertTrue(outcome is ResolveOutcome.Failed)
        assertEquals(0, native.calls)
    }

    @Test
    fun unResultadoVacioDelPrincipalCuentaComoFallo() = runBlocking {
        val primary = FakeResolver { DownloadMedia() }
        val native = FakeResolver { sampleMedia }
        val chain = ResolverChain(Platform.TIKTOK, primary, native)

        val outcome = chain.resolve("https://www.tiktok.com/@a/video/1", NativeFallbackPolicy.ASK)

        assertTrue(outcome is ResolveOutcome.FallbackAvailable)
    }

    @Test
    fun siElPropioTambienFallaSeDevuelveSuError() = runBlocking {
        val primary = FakeResolver { throw IOException("servicio caido") }
        val native = FakeResolver { throw IOException("sin medios publicos") }
        val chain = ResolverChain(Platform.FACEBOOK, primary, native)

        val outcome = chain.resolve("https://www.facebook.com/watch/?v=1", NativeFallbackPolicy.ALLOW)

        val failure = outcome as ResolveOutcome.Failed
        assertEquals("sin medios publicos", failure.error.message)
    }

    @Test
    fun youtubeNoTieneMetodoPropio() = runBlocking {
        val primary = FakeResolver { throw IOException("sin audio") }
        val chain = ResolverChain(Platform.YOUTUBE, primary, native = null)

        val outcome = chain.resolve("https://www.youtube.com/watch?v=dQw4w9WgXcQ", NativeFallbackPolicy.ASK)

        assertTrue(outcome is ResolveOutcome.Failed)
        assertEquals(false, chain.hasNativeFallback)
    }

    @Test
    fun laAutorizacionExplicitaEjecutaElPropioAunqueLaPoliticaSeaPreguntar() = runBlocking {
        val primary = FakeResolver { throw IOException("servicio caido") }
        val native = FakeResolver { sampleMedia }
        val chain = ResolverChain(Platform.TIKTOK, primary, native)

        val outcome = chain.resolveNative("https://www.tiktok.com/@a/video/1")

        assertEquals(ResolveOutcome.Success(sampleMedia, ResolveEngine.NATIVE), outcome)
        assertEquals(1, native.calls)
    }

    @Test
    fun unResultadoSoloConAudioDelPrincipalTambienEsValido() = runBlocking {
        val audioOnly = DownloadMedia(mp3Url = "https://cdn.example.test/audio.mp3")
        val primary = FakeResolver { audioOnly }
        val native = FakeResolver { throw IOException("no deberia ejecutarse") }
        val chain = ResolverChain(Platform.TIKTOK, primary, native)

        val outcome = chain.resolve("https://www.tiktok.com/@a/video/1", NativeFallbackPolicy.ASK)

        assertEquals(ResolveOutcome.Success(audioOnly, ResolveEngine.PRIMARY), outcome)
        assertEquals(0, native.calls)
    }

    @Test
    fun sinMetodoPropioLaAutorizacionExplicitaFalla() = runBlocking {
        val chain = ResolverChain(Platform.YOUTUBE, FakeResolver { sampleMedia }, native = null)

        val outcome = chain.resolveNative("https://www.youtube.com/watch?v=dQw4w9WgXcQ")

        assertTrue(outcome is ResolveOutcome.Failed)
    }

    @Test
    fun laVerificacionDelPrincipalSeOfreceAlMetodoPropioSinLanzarla() = runBlocking {
        val primary = FakeResolver { throw VerificationRequiredException() }
        val native = FakeResolver { sampleMedia }
        val chain = ResolverChain(Platform.FACEBOOK, primary, native)

        val outcome = chain.resolve("https://www.facebook.com/watch/?v=1", NativeFallbackPolicy.ASK)

        assertTrue(outcome is ResolveOutcome.FallbackAvailable)
        assertEquals(0, native.calls)
    }
}
