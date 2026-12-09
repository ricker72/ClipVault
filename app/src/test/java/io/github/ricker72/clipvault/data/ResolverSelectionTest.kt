package io.github.ricker72.clipvault.data

import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test
import io.github.ricker72.clipvault.data.newPipeFor

class ResolverSelectionTest {

    private val resolver = object : PlatformResolver {
        override suspend fun resolve(url: String): DownloadMedia = throw UnsupportedOperationException()
    }

    @Test
    fun youtubeKeepsNewPipe() {
        assertSame(resolver, newPipeFor(Platform.YOUTUBE, resolver))
    }

    @Test
    fun tiktokDropsNewPipe() {
        assertNull(newPipeFor(Platform.TIKTOK, resolver))
    }

    @Test
    fun facebookDropsNewPipe() {
        assertNull(newPipeFor(Platform.FACEBOOK, resolver))
    }

    @Test
    fun nullNewPipeStaysNull() {
        assertNull(newPipeFor(Platform.YOUTUBE, null))
    }
}
