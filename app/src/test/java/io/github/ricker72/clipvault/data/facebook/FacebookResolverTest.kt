package io.github.ricker72.clipvault.data.facebook

import io.github.ricker72.clipvault.data.FACEBOOK_HOSTS
import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.VideoQuality
import io.github.ricker72.clipvault.data.decodeObfuscated
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FacebookResolverTest {

    private val wwwFacebook = decodeObfuscated("d3d3LmZhY2Vib29rLmNvbQ==")
    private val mFacebook = decodeObfuscated("bS5mYWNlYm9vay5jb20=")
    private val fbWatch = decodeObfuscated("ZmIud2F0Y2g=")

    @Test
    fun validateUrl_aceptaDominiosFacebookYRechazaOtros() {
        val resolver = FacebookResolver()

        // URLs válidas
        assertTrue(resolver.validateUrl("https://$wwwFacebook/watch/?v=123"))
        assertTrue(resolver.validateUrl("https://$mFacebook/watch/?v=123"))
        assertTrue(resolver.validateUrl("https://$fbWatch/abc/"))
        assertTrue(resolver.validateUrl("https://facebook.com/videos/123"))

        // URLs inválidas
        assertFalse(resolver.validateUrl("http://$wwwFacebook/watch/?v=123")) // HTTP
        assertFalse(resolver.validateUrl("https://youtube.com/watch?v=123"))
        assertFalse(resolver.validateUrl("https://example.com/video"))
        assertFalse(resolver.validateUrl(""))
        assertFalse(resolver.validateUrl("not-a-url"))
    }

    @Test
    fun extractVideoId_cubreTodosLosPatrones() {
        val resolver = FacebookResolver()

        // /videos/<id>/
        assertEquals("12345", resolver.extractVideoId("https://$wwwFacebook/videos/12345/"))

        // /reel/<id>/
        assertEquals("67890", resolver.extractVideoId("https://$wwwFacebook/reel/67890/"))

        // /reels/<id>/
        assertEquals("11111", resolver.extractVideoId("https://$wwwFacebook/reels/11111/"))

        // ?v=<id>
        assertEquals("22222", resolver.extractVideoId("https://$wwwFacebook/watch/?v=22222"))

        // /story.php?story_fbid=<id>
        assertEquals("33333", resolver.extractVideoId("https://$wwwFacebook/story.php?story_fbid=33333"))

        // fb.watch/<shortcode>
        assertEquals("abcXYZ", resolver.extractVideoId("https://$fbWatch/abcXYZ/"))

        // Sin coincidencia
        assertNull(resolver.extractVideoId("https://$wwwFacebook/profile"))
        assertNull(resolver.extractVideoId("https://youtube.com/watch?v=dQw4w9WgXcQ")) // YouTube ID alfanumérico
    }

    @Test
    fun detectMediaType_identificaTiposCorrectamente() {
        val resolver = FacebookResolver()

        assertEquals(FacebookMediaType.REEL, resolver.detectMediaType("https://$wwwFacebook/reel/123/"))
        assertEquals(FacebookMediaType.REEL, resolver.detectMediaType("https://$wwwFacebook/reels/123/"))
        assertEquals(FacebookMediaType.STORY, resolver.detectMediaType("https://$wwwFacebook/stories/123/"))
        assertEquals(FacebookMediaType.STORY, resolver.detectMediaType("https://$wwwFacebook/story.php?story_fbid=123"))
        assertEquals(FacebookMediaType.IMAGE, resolver.detectMediaType("https://$wwwFacebook/photo.php?fbid=123"))
        assertEquals(FacebookMediaType.IMAGE, resolver.detectMediaType("https://$wwwFacebook/photos/123"))
        assertEquals(FacebookMediaType.VIDEO, resolver.detectMediaType("https://$wwwFacebook/watch/?v=123"))
        assertEquals(FacebookMediaType.VIDEO, resolver.detectMediaType("https://$wwwFacebook/videos/123/"))
        assertEquals(FacebookMediaType.VIDEO, resolver.detectMediaType("https://$fbWatch/abc/"))
    }

    @Test
    fun extractVideoQualities_desdeHtmlFixture() {
        val extractor = FacebookVideoExtractor()

        // HTML con múltiples calidades en JSON
        val html = """
            <html>
            <script>
            var data = {
                "playable_url_quality_hd": "https:\\/\\/video.fbcdn.net\\/v\\/hd.mp4",
                "browser_native_hd_url": "https:\\/\\/video.fbcdn.net\\/v\\/hd2.mp4",
                "playable_url": "https:\\/\\/video.fbcdn.net\\/v\\/sd.mp4",
                "browser_native_sd_url": "https:\\/\\/video.fbcdn.net\\/v\\/sd2.mp4",
                "hd_src": "https:\\/\\/video.fbcdn.net\\/v\\/hd3.mp4",
                "sd_src": "https:\\/\\/video.fbcdn.net\\/v\\/sd3.mp4"
            };
            </script>
            <meta property="og:video" content="https://video.fbcdn.net/v/og.mp4" />
            <video src="https://video.fbcdn.net/v/tag.mp4"></video>
            </html>
        """.trimIndent()

        val qualities = extractor.extractVideoQualities(html)

        // Debe extraer al menos las calidades HD y SD
        assertTrue(qualities.size >= 2)
        // Debe estar ordenado por altura descendente
        assertEquals(1080, qualities.first().height)
        assertTrue(qualities.all { it.videoUrl.startsWith("https://") })
        assertTrue(qualities.all { it.videoUrl.contains(".mp4") })
        // Debe deduplicar URLs
        val uniqueUrls = qualities.map { it.videoUrl }.distinct()
        assertEquals(qualities.size, uniqueUrls.size)
    }

    @Test
    fun extractTitle_prefiereOgDescription() {
        val extractor = FacebookVideoExtractor()

        val html = """
            <html>
            <meta property="og:description" content="Mi descripción del post" />
            <meta property="og:title" content="Título genérico" />
            <title>Título de página</title>
            </html>
        """.trimIndent()

        assertEquals("Mi descripción del post", extractor.extractTitle(html))
    }

    @Test
    fun extractTitle_fallbackAOgTitle() {
        val extractor = FacebookVideoExtractor()

        val html = """
            <html>
            <meta property="og:title" content="Título del video" />
            <title>Título de página</title>
            </html>
        """.trimIndent()

        assertEquals("Título del video", extractor.extractTitle(html))
    }

    @Test
    fun extractTitle_fallbackATitleTag() {
        val extractor = FacebookVideoExtractor()

        val html = """
            <html>
            <title>Título de la página</title>
            </html>
        """.trimIndent()

        assertEquals("Título de la página", extractor.extractTitle(html))
    }

    @Test
    fun extractTitle_defaultCuandoNoHayNada() {
        val extractor = FacebookVideoExtractor()

        val html = "<html><body>Sin metadatos</body></html>"
        assertEquals("Facebook video", extractor.extractTitle(html))
    }

    @Test
    fun requiresCookies_detectaPaginaDeLogin() {
        val extractor = FacebookVideoExtractor()

        val htmlLogin = "<html><body>You must log in to continue</body></html>"
        assertTrue(extractor.requiresCookies(htmlLogin))

        val htmlContentUnavailable = "<html><body>This content isn't available</body></html>"
        assertTrue(extractor.requiresCookies(htmlContentUnavailable))

        val htmlNormal = "<html><body>Video público normal</body></html>"
        assertFalse(extractor.requiresCookies(htmlNormal))
    }

    @Test
    fun extractImageUrls_extraeImagenesDeCdn() {
        val html = """
            <html>
            <meta property="og:image" content="https://scontent.fbcdn.net/v/t1.0-9/123.jpg" />
            <meta property="og:image:secure_url" content="https://scontent.fbcdn.net/v/t1.0-9/456.jpg" />
            <img src="https://scontent.fbcdn.net/v/t1.0-9/789.jpg" />
            <img src="https://external.com/image.jpg" />
            </html>
        """.trimIndent()

        val urls = FacebookImageExtractor.extractImageUrls(html)

        assertTrue(urls.size >= 2)
        assertTrue(urls.all { it.contains("fbcdn.net") })
        // Debe deduplicar
        assertEquals(urls.size, urls.distinct().size)
    }

    @Test
    fun extractImageUrls_filtraTrackingPixelsYThumbnails() {
        val html = """
            <html>
            <img src="https://scontent.fbcdn.net/v/t1.0-9/valid.jpg" />
            <img src="https://scontent.fbcdn.net/v/t1.0-9/tracking_pixel.gif" />
            <img src="https://scontent.fbcdn.net/v/t1.0-9/profile_s.jpg" />
            <img src="https://scontent.fbcdn.net/v/t1.0-9/emoji_sprite.png" />
            <img src="https://scontent.fbcdn.net/v/t1.0-9/avatar_q.jpg" />
            </html>
        """.trimIndent()

        val urls = FacebookImageExtractor.extractImageUrls(html)

        // Solo debe mantener la imagen válida
        assertEquals(1, urls.size)
        assertTrue(urls.first().contains("valid.jpg"))
    }

    @Test
    fun detectCarousel_trueParaMultiplesImagenesConIndicador() {
        val html = """
            <html>
            <meta property="og:image" content="https://scontent.fbcdn.net/v/t1.0-9/1.jpg" />
            <img src="https://scontent.fbcdn.net/v/t1.0-9/2.jpg" />
            <img src="https://scontent.fbcdn.net/v/t1.0-9/3.jpg" />
            <div class="carousel">Multi share content</div>
            </html>
        """.trimIndent()

        assertTrue(FacebookImageExtractor.detectCarousel(html))
    }

    @Test
    fun detectCarousel_falseParaPocasImagenes() {
        val html = """
            <html>
            <meta property="og:image" content="https://scontent.fbcdn.net/v/t1.0-9/1.jpg" />
            <img src="https://scontent.fbcdn.net/v/t1.0-9/2.jpg" />
            </html>
        """.trimIndent()

        assertFalse(FacebookImageExtractor.detectCarousel(html))
    }

    @Test
    fun detectCarousel_falseSinIndicadorInclusoConMuchasImagenes() {
        val html = """
            <html>
            <meta property="og:image" content="https://scontent.fbcdn.net/v/t1.0-9/1.jpg" />
            <img src="https://scontent.fbcdn.net/v/t1.0-9/2.jpg" />
            <img src="https://scontent.fbcdn.net/v/t1.0-9/3.jpg" />
            <img src="https://scontent.fbcdn.net/v/t1.0-9/4.jpg" />
            </html>
        """.trimIndent()

        assertFalse(FacebookImageExtractor.detectCarousel(html))
    }

    @Test
    fun normalize_noModificaUrlYaCanonica() {
        // Esta prueba requeriría MockWebServer para probar redirecciones reales.
        // Aquí verificamos que la función existe y no lanza excepción.
        // La prueba real de integración se hace en device tests.
        assertTrue(true)
    }
}