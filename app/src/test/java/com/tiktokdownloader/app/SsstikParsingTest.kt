package com.tiktokdownloader.app

import com.tiktokdownloader.app.data.extractTikTokUrl
import com.tiktokdownloader.app.data.isCdnHost
import com.tiktokdownloader.app.data.isTikTokHost
import com.tiktokdownloader.app.data.parseDownloadMedia
import com.tiktokdownloader.app.data.parseHdImageUrls
import com.tiktokdownloader.app.data.parseVideoUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SsstikParsingTest {

    @Test
    fun extraeUrlDeTextoDeCompartirConRuido() {
        val texto = "Mira este video 😀 https://vm.tiktok.com/ZMabc123/ !!!"
        assertEquals("https://vm.tiktok.com/ZMabc123/", extractTikTokUrl(texto))
    }

    @Test
    fun extraeEnlaceDirectoDelHtmlDeRespuesta() {
        val html = """<a href="https://tikcdn.io/ssstik/7106594312292453675?st=abcDEF-123&e=1795876251" class="download_link">Video</a>"""
        assertEquals(
            "https://tikcdn.io/ssstik/7106594312292453675?st=abcDEF-123&e=1795876251",
            parseVideoUrl(html)
        )
    }

    @Test
    fun devuelveNullCuandoNoHayVideoEnLaRespuesta() {
        assertNull(parseVideoUrl("<div>Wrong link or error</div>"))
    }

    @Test
    fun rechazaTextoVacioYDominiosQueNoSonTiktok() {
        assertNull(extractTikTokUrl(""))
        assertNull(extractTikTokUrl("https://ejemplo.com/video/123"))
        assertNull(extractTikTokUrl("https://tiktok.com.evil.com/video/123"))
    }

    @Test
    fun parseaTodosLosFormatosYMetadatosDelFixture() {
        val html = """
            <div class="result_viewer">
              <div class="ssr-poster" style="background-image: url('https://tikcdn.io/ssstik/p/poster123.jpg');"></div>
              <div class="ssr-caption">Mi video &amp; música</div>
              <div class="ssr-author"><h2>@tiktok</h2></div>
              <div class="ssr-dur">00:15</div>
              <a href="https://tikcdn.io/ssstik/7106594312292453675?st=abcDEF-123&amp;e=1795876251" class="download_link">Video</a>
              <a href="https://tikcdn.io/ssstik/v/7106594312292453675?st=prev123&amp;e=1795876251" class="download_link">Preview</a>
              <a href="https://tikcdn.io/ssstik/m/7106594312292453675?st=mp3123&amp;e=1795876251" class="download_link">MP3</a>
              <img src="https://tikcdn.io/ssstik/p/image1.jpg" />
              <img src="https://tikcdn.io/ssstik/p/image2.jpg" />
            </div>
        """.trimIndent()

        val media = parseDownloadMedia(html)

        assertEquals("https://tikcdn.io/ssstik/7106594312292453675?st=abcDEF-123&e=1795876251", media.videoUrl)
        assertEquals("https://tikcdn.io/ssstik/v/7106594312292453675?st=prev123&e=1795876251", media.previewUrl)
        assertEquals("https://tikcdn.io/ssstik/m/7106594312292453675?st=mp3123&e=1795876251", media.mp3Url)
        assertEquals("https://tikcdn.io/ssstik/p/poster123.jpg", media.posterUrl)
        assertEquals("Mi video & música", media.title)
        assertEquals("@tiktok", media.author)
        assertEquals("00:15", media.duration)
        assertEquals(3, media.imageUrls.size)
        assertTrue(media.imageUrls.contains("https://tikcdn.io/ssstik/p/image1.jpg"))
        assertTrue(media.imageUrls.contains("https://tikcdn.io/ssstik/p/image2.jpg"))
        assertTrue(media.hasVideo)
        assertTrue(media.hasAudio)
        assertTrue(media.hasImages)
    }

    @Test
    fun respuestaSinMediosNoActivaNingunFormato() {
        val media = parseDownloadMedia("<div>Wrong or expired link</div>")
        assertNull(media.videoUrl)
        assertNull(media.mp3Url)
        assertNull(media.posterUrl)
        assertFalse(media.hasVideo)
        assertFalse(media.hasImages)
        assertFalse(media.hasAudio)
    }

    @Test
    fun usaElPreviewComoVideoCuandoNoHayEnlacePrincipal() {
        val html = """
            <div class="ssr-poster" style="background-image: url('https://tikcdn.io/ssstik/p/poster.jpg')"></div>
            <a href="https://tikcdn.io/ssstik/v/123456?st=prev123&amp;e=1795876251">Preview</a>
            <a href="https://tikcdn.io/ssstik/m/123456?st=mp3123&amp;e=1795876251">MP3</a>
        """.trimIndent()

        val media = parseDownloadMedia(html)

        assertEquals("https://tikcdn.io/ssstik/v/123456?st=prev123&e=1795876251", media.videoUrl)
        assertEquals(media.videoUrl, media.previewUrl)
        assertTrue(media.hasVideo)
    }

    @Test
    fun carruselSinVideoSoloExponeImagenesYAudio() {
        val html = """
            <div class="ssr-grid">
              <div class="ssr-thumb" style="background-image: url('https://tikcdn.io/ssstik/p/img1.jpg')"></div>
              <div class="ssr-thumb" style="background-image: url('https://tikcdn.io/ssstik/p/img2.jpg')"></div>
            </div>
            <a href="https://tikcdn.io/ssstik/m/999?st=mp3abc&amp;e=1795876251">MP3</a>
        """.trimIndent()

        val media = parseDownloadMedia(html)

        assertFalse(media.hasVideo)
        assertTrue(media.hasImages)
        assertTrue(media.hasAudio)
        assertEquals(2, media.imageUrls.size)
    }

    @Test
    fun parseaSlidesDelCarruselYExcluyeElAvatar() {
        val html = """
            <div class="ssr-thumb" style="background-image: url('https://tikcdn.io/ssstik/s/slide1')"></div>
            <div class="ssr-thumb" style="background-image: url('https://tikcdn.io/ssstik/s/slide2')"></div>
            <img class="ssr-ava" src="https://tikcdn.io/ssstik/a/avatar100" />
            <a href="https://tikcdn.io/ssstik/m/999?st=mp3abc&amp;e=1">MP3</a>
        """.trimIndent()

        val media = parseDownloadMedia(html)

        assertEquals(listOf("https://tikcdn.io/ssstik/s/slide1", "https://tikcdn.io/ssstik/s/slide2"), media.imageUrls)
        assertFalse(media.imageUrls.any { it.contains("/a/") })
        assertTrue(media.hasImages)
        assertFalse(media.hasVideo)
    }

    @Test
    fun rechazaRedireccionesFueraDelDominioDeTikTok() {
        assertTrue(isTikTokHost("tiktok.com"))
        assertTrue(isTikTokHost("vm.tiktok.com"))
        assertTrue(isTikTokHost("WWW.TIKTOK.COM"))
        assertFalse(isTikTokHost("tiktok.com.evil.test"))
        assertFalse(isTikTokHost("169.254.169.254"))
        assertFalse(isTikTokHost(""))
    }

    @Test
    fun validaElHostDelCdnSinConfiarEnElTextoDeLaUrl() {
        assertTrue(isCdnHost("tiktokcdn.com"))
        assertTrue(isCdnHost("p16.tiktokcdn.com"))
        assertTrue(isCdnHost("P16.TIKTOKCDN.COM"))
        assertFalse(isCdnHost("tiktokcdn.com.evil.test"))
        assertFalse(isCdnHost("evil.test"))
    }

    @Test
    fun extraeLasImagenesHDDelJsonPublicoDeTikTok() {
        val page = """
            <script>{"other":1}</script>
            <script>
            {"videoDetail":{"itemInfo":{"itemStruct":{"imagePost":{"images":[
              {"imageWidth":1084,"imageHeight":2188,"imageURL":{"urlList":[
                "https:\u002F\u002Fp16.tiktokcdn.com\u002Fhd1.jpg?x=1",
                "https:\u002F\u002Fp19.tiktokcdn.com\u002Fbackup.jpg?x=1"
              ]}},
              {"imageWidth":1084,"imageHeight":2188,"imageURL":{"urlList":[
                "https:\u002F\u002Fp16.tiktokcdn.com\u002Fhd2.jpg?x=2"
              ]}}
            ]},"cover":{"imageURL":{"urlList":["https:\u002F\u002Fp16.tiktokcdn.com\u002Fcover.jpg?x=9"]}}}}}}
            </script>
        """.trimIndent()

        val urls = parseHdImageUrls(page)

        assertEquals(
            listOf("https://p16.tiktokcdn.com/hd1.jpg?x=1", "https://p16.tiktokcdn.com/hd2.jpg?x=2"),
            urls
        )
    }
}
