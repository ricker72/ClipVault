package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.DownloadMedia
import io.github.ricker72.clipvault.data.ExternalFallbackPolicy
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.PlatformResolver
import io.github.ricker72.clipvault.data.ResolveEngine
import io.github.ricker72.clipvault.data.ResolveOutcome
import io.github.ricker72.clipvault.data.ResolverChain
import io.github.ricker72.clipvault.data.YtDlpUpdater
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private val sampleMedia = DownloadMedia(videoUrl = "https://cdn.example.test/video.mp4")

private class TestResolver(
    var calls: Int = 0,
    private val block: suspend (String) -> DownloadMedia
) : PlatformResolver {
    override suspend fun resolve(url: String): DownloadMedia {
        calls++
        return block(url)
    }
}

class ResolverChainTest {

    @Test
    fun newPipeGanaYNoTocaLosDemas() = runBlocking {
        val newPipe = TestResolver { _: String -> sampleMedia }
        val own = TestResolver { _: String -> throw IOException("no debería ejecutarse") }
        val ytDlp = TestResolver { _: String -> throw IOException("no debería ejecutarse") }
        val chain = ResolverChain(Platform.YOUTUBE, newPipe, own, ytDlp, null, null)

        val outcome = chain.resolve("https://www.youtube.com/watch?v=dQw4w9WgXcQ")

        assertEquals(ResolveOutcome.Success(sampleMedia, ResolveEngine.NEWPIPE), outcome)
        assertEquals(1, newPipe.calls)
        assertEquals(0, own.calls)
        assertEquals(0, ytDlp.calls)
    }

    @Test
    fun ownGanaCuandoNewPipeFalla() = runBlocking {
        val newPipe = TestResolver { _: String -> throw IOException("new pipe falló") }
        val own = TestResolver { _: String -> sampleMedia }
        val ytDlp = TestResolver { _: String -> throw IOException("no debería ejecutarse") }
        val chain = ResolverChain(Platform.YOUTUBE, newPipe, own, ytDlp, null, null)

        val outcome = chain.resolve("https://www.youtube.com/watch?v=dQw4w9WgXcQ")

        assertEquals(ResolveOutcome.Success(sampleMedia, ResolveEngine.OWN), outcome)
        assertEquals(1, newPipe.calls)
        assertEquals(1, own.calls)
        assertEquals(0, ytDlp.calls)
    }

    @Test
    fun ytDlpGanaCuandoNewPipeYOwnFallan() = runBlocking {
        val newPipe = TestResolver { _: String -> throw IOException("new pipe falló") }
        val own = TestResolver { _: String -> throw IOException("own falló") }
        val ytDlp = TestResolver { _: String -> sampleMedia }
        val chain = ResolverChain(Platform.YOUTUBE, newPipe, own, ytDlp, null, null)

        val outcome = chain.resolve("https://www.youtube.com/watch?v=dQw4w9WgXcQ")

        assertEquals(ResolveOutcome.Success(sampleMedia, ResolveEngine.YTDLP), outcome)
        assertEquals(1, newPipe.calls)
        assertEquals(1, own.calls)
        assertEquals(1, ytDlp.calls)
    }

    @Test
    fun conPoliticaAskSinConsentimientoDevuelveFallbackAvailable() = runBlocking {
        val newPipe = TestResolver { _: String -> throw IOException("falló") }
        val own = TestResolver { _: String -> throw IOException("falló") }
        val ytDlp = TestResolver { _: String -> throw IOException("falló") }
        val external = TestResolver { _: String -> sampleMedia }
        val chain = ResolverChain(Platform.TIKTOK, newPipe, own, ytDlp, external, null)

        val outcome = chain.resolve("https://www.tiktok.com/@user/video/1", ExternalFallbackPolicy.ASK)

        assertTrue(outcome is ResolveOutcome.FallbackAvailable)
        assertEquals(0, external.calls)
    }

    @Test
    fun conPoliticaAllowEjecutaExternalSinPreguntar() = runBlocking {
        val newPipe = TestResolver { _: String -> throw IOException("falló") }
        val own = TestResolver { _: String -> throw IOException("falló") }
        val ytDlp = TestResolver { _: String -> throw IOException("falló") }
        val external = TestResolver { _: String -> sampleMedia }
        val chain = ResolverChain(Platform.TIKTOK, newPipe, own, ytDlp, external, null)

        val outcome = chain.resolve("https://www.tiktok.com/@user/video/1", ExternalFallbackPolicy.ALLOW)

        assertEquals(ResolveOutcome.Success(sampleMedia, ResolveEngine.EXTERNAL), outcome)
        assertEquals(1, external.calls)
    }

    @Test
    fun conPoliticaDenyNoEjecutaExternal() = runBlocking {
        val newPipe = TestResolver { _: String -> throw IOException("falló") }
        val own = TestResolver { _: String -> throw IOException("falló") }
        val ytDlp = TestResolver { _: String -> throw IOException("falló") }
        val external = TestResolver { _: String -> sampleMedia }
        val chain = ResolverChain(Platform.TIKTOK, newPipe, own, ytDlp, external, null)

        val outcome = chain.resolve("https://www.tiktok.com/@user/video/1", ExternalFallbackPolicy.DENY)

        assertTrue(outcome is ResolveOutcome.Failed)
        assertEquals(0, external.calls)
    }
}
