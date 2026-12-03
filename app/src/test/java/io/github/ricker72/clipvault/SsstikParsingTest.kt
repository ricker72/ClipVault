package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.HdDownloadRequest
import io.github.ricker72.clipvault.data.SsstikRepository
import io.github.ricker72.clipvault.data.buildTikTokQualities
import io.github.ricker72.clipvault.data.extractTikTokUrl
import io.github.ricker72.clipvault.data.isCdnHost
import io.github.ricker72.clipvault.data.isTikTokHost
import io.github.ricker72.clipvault.data.parseDownloadMedia
import io.github.ricker72.clipvault.data.parseHdImageUrls
import io.github.ricker72.clipvault.data.parseHdRedirect
import io.github.ricker72.clipvault.data.parseHdRequest
import io.github.ricker72.clipvault.data.parseVideoUrl
import io.github.ricker72.clipvault.data.VideoQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SsstikParsingTest {

    private val video = TestUrls.tiktok("7106594312292453675?st=abcDEF-123&e=1795876251")
    private val preview = TestUrls.tiktok("v/7106594312292453675?st=prev123&e=1795876251")
    private val mp3 = TestUrls.tiktok("m/7106594312292453675?st=mp3123&e=1795876251")
    private val poster = TestUrls.tiktok("p/poster123.jpg")
    private val image1 = TestUrls.tiktok("p/image1.jpg")
    private val image2 = TestUrls.tiktok("p/image2.jpg")

    @Test
    fun extraeUrlDeTextoDeCompartirConRuido() {
        val texto = "Mira este video 😀 ${TestUrls.tiktokShort} !!!"
        assertEquals(TestUrls.tiktokShort, extractTikTokUrl(texto))
    }

    @Test
    fun extraeEnlaceDirectoDelHtmlDeRespuesta() {
        val html = """<a href="$video" class="download_link">Video</a>"""
        assertEquals(video, parseVideoUrl(html))
    }

    @Test
    fun devuelveNullCuandoNoHayVideoEnLaRespuesta() {
        assertNull(parseVideoUrl("<div>Wrong link or error</div>"))
    }

    @Test
    fun rechazaTextoVacioYDominiosQueNoSonTiktok() {
        assertNull(extractTikTokUrl(""))
        assertNull(extractTikTokUrl(TestUrls.youtubeWatch))
        assertNull(extractTikTokUrl(TestUrls.tiktokLookalike))
    }

    @Test
    fun parseaTodosLosFormatosYMetadatosDelFixture() {
        val html = """
            <div class="result_viewer">
              <div class="ssr-poster" style="background-image: url('$poster');"></div>
              <div class="ssr-caption">Mi video &amp; música</div>
              <div class="ssr-author"><h2>@tiktok</h2></div>
              <div class="ssr-dur">00:15</div>
              <a href="${video.replace("&", "&amp;")}" class="download_link">Video</a>
              <a href="${preview.replace("&", "&amp;")}" class="download_link">Preview</a>
              <a href="${mp3.replace("&", "&amp;")}" class="download_link">MP3</a>
              <img src="$image1" />
              <img src="$image2" />
            </div>
        """.trimIndent()

        val media = parseDownloadMedia(html)

        assertEquals(video, media.videoUrl)
        assertEquals(preview, media.previewUrl)
        assertEquals(mp3, media.mp3Url)
        assertEquals(poster, media.posterUrl)
        assertEquals("Mi video & música", media.title)
        assertEquals("@tiktok", media.author)
        assertEquals("00:15", media.duration)
        assertEquals(3, media.imageUrls.size)
        assertTrue(media.imageUrls.contains(image1))
        assertTrue(media.imageUrls.contains(image2))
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
        val shortPreview = TestUrls.tiktok("v/123456?st=prev123&e=1795876251")
        val shortMp3 = TestUrls.tiktok("m/123456?st=mp3123&e=1795876251")
        val html = """
            <div class="ssr-poster" style="background-image: url('${TestUrls.tiktok("p/poster.jpg")}')"></div>
            <a href="${shortPreview.replace("&", "&amp;")}">Preview</a>
            <a href="${shortMp3.replace("&", "&amp;")}">MP3</a>
        """.trimIndent()

        val media = parseDownloadMedia(html)

        assertEquals(shortPreview, media.videoUrl)
        assertEquals(media.videoUrl, media.previewUrl)
        assertTrue(media.hasVideo)
    }

    @Test
    fun carruselSinVideoSoloExponeImagenesYAudio() {
        val html = """
            <div class="ssr-grid">
              <div class="ssr-thumb" style="background-image: url('${TestUrls.tiktok("p/img1.jpg")}')"></div>
              <div class="ssr-thumb" style="background-image: url('${TestUrls.tiktok("p/img2.jpg")}')"></div>
            </div>
            <a href="${TestUrls.tiktok("m/999?st=mp3abc&amp;e=1795876251")}">MP3</a>
        """.trimIndent()

        val media = parseDownloadMedia(html)

        assertFalse(media.hasVideo)
        assertTrue(media.hasImages)
        assertTrue(media.hasAudio)
        assertEquals(2, media.imageUrls.size)
    }

    @Test
    fun parseaSlidesDelCarruselYExcluyeElAvatar() {
        val slide1 = TestUrls.tiktok("s/slide1")
        val slide2 = TestUrls.tiktok("s/slide2")
        val avatar = TestUrls.tiktok("a/avatar100")
        val html = """
            <div class="ssr-thumb" style="background-image: url('$slide1')"></div>
            <div class="ssr-thumb" style="background-image: url('$slide2')"></div>
            <img class="ssr-ava" src="$avatar" />
            <a href="${TestUrls.tiktok("m/999?st=mp3abc&amp;e=1")}">MP3</a>
        """.trimIndent()

        val media = parseDownloadMedia(html)

        assertEquals(listOf(slide1, slide2), media.imageUrls)
        assertFalse(media.imageUrls.any { it.startsWith(TestUrls.tiktok("a/")) })
        assertTrue(media.hasImages)
        assertFalse(media.hasVideo)
    }

    @Test
    fun rechazaRedireccionesFueraDelDominioDeTikTok() {
        assertTrue(isTikTokHost(TestUrls.hostOf(TestUrls.tiktokPost)))
        assertTrue(isTikTokHost(TestUrls.hostOf(TestUrls.tiktokShort)))
        assertTrue(isTikTokHost(TestUrls.hostOf(TestUrls.tiktokPost).uppercase()))
        assertFalse(isTikTokHost(TestUrls.hostOf(TestUrls.tiktokLookalike)))
        assertFalse(isTikTokHost(TestUrls.linkLocalIp))
        assertFalse(isTikTokHost(""))
    }

    @Test
    fun validaElHostDelCdnSinConfiarEnElTextoDeLaUrl() {
        assertTrue(isCdnHost(TestUrls.hostOf(TestUrls.cdn("hd.jpg?x=1"))))
        assertTrue(isCdnHost(TestUrls.hostOf(TestUrls.cdn("hd.jpg?x=1", TestUrls.cdnP19))))
        assertTrue(isCdnHost(TestUrls.hostOf(TestUrls.cdn("hd.jpg?x=1")).uppercase()))
        assertFalse(isCdnHost(TestUrls.hostOf(TestUrls.forbidden("hd.jpg"))))
        assertFalse(isCdnHost(TestUrls.forbiddenHost))
    }

    @Test
    fun extraeLasImagenesHDDelJsonPublicoDeTikTok() {
        val hd1 = TestUrls.jsonEscaped(TestUrls.cdn("hd1.jpg?x=1"))
        val hd2 = TestUrls.jsonEscaped(TestUrls.cdn("hd2.jpg?x=2", TestUrls.cdnP19))
        val cover = TestUrls.jsonEscaped(TestUrls.cdn("cover.jpg?x=9"))
        val page = """
            <script>{"other":1}</script>
            <script>
            {"videoDetail":{"itemInfo":{"itemStruct":{"imagePost":{"images":[
              {"imageWidth":1084,"imageHeight":2188,"imageURL":{"urlList":[
                "$hd1",
                "$hd2"
              ]}},
              {"imageWidth":1084,"imageHeight":2188,"imageURL":{"urlList":[
                "${TestUrls.jsonEscaped(TestUrls.cdn("hd2.jpg?x=2"))}"
              ]}}
            ]},"cover":{"imageURL":{"urlList":["$cover"]}}}}}}
            </script>
        """.trimIndent()

        val urls = parseHdImageUrls(page)

        assertEquals(
            listOf(TestUrls.cdn("hd1.jpg?x=1"), TestUrls.cdn("hd2.jpg?x=2")),
            urls
        )
    }

    @Test
    fun parseaLaPeticionHdDelBotonSinMarcaDeAgua() {
        val direct = "/abc?url=YVJHSEw5==PT13TjNBak01QURONGdqTTFrVE41UVRNMlVqTQ__=="
        val html = """
            <a id="hd_download" data-directurl="$direct" class="download_link without_watermark_hd quality-best">
            <span>Without watermark HD</span></a>
            <input type="hidden" name="tt" value="YVJHSEw5">
        """.trimIndent()

        val request = parseHdRequest(html)

        assertEquals(HdDownloadRequest(direct, "YVJHSEw5"), request)
    }

    @Test
    fun parseaPeticionHdDevuelveNullSinToken() {
        val html = """
            <a id="hd_download" data-directurl="/abc?url=abc" class="download_link">
            <span>HD</span></a>
        """.trimIndent()

        assertNull(parseHdRequest(html))
    }

    @Test
    fun parseaPeticionHdDevuelveNullSinDirectUrl() {
        val html = """
            <input type="hidden" name="tt" value="YVJHSEw5">
        """.trimIndent()

        assertNull(parseHdRequest(html))
    }

    @Test
    fun parseaRedireccionHdSoloAceptaHttpsYHostDeTiktok() {
        val hd = "https://tikcdn.io/ssstik/aHR0cHM6Ly92MTYudG9rY2RuLmNvbS9kZjE="
        assertEquals(hd, parseHdRedirect(hd))
        assertEquals(hd, parseHdRedirect("  $hd  "))
        assertTrue(parseHdRedirect(hd.uppercase()) != null)

        assertNull(parseHdRedirect("http://tikcdn.io/ssstik/x"))
        assertNull(parseHdRedirect("https://evil.com/ssstik/x"))
        assertNull(parseHdRedirect("/abc?url=dl"))
        assertNull(parseHdRedirect(""))
        assertNull(parseHdRedirect(null))
    }

    @Test
    fun construyeCalidadesHdPrimeroYDespuesSd() {
        val sd = TestUrls.tiktok("7106594312292453675?st=abc&e=1795876251")
        val hd = "https://tikcdn.io/ssstik/aHR0cHM6Ly92MTYudG9rY2RuLmNvbS9kZjE="

        val ambas = buildTikTokQualities(sd, hd)
        assertEquals(2, ambas.size)
        assertEquals("HD", ambas[0].label)
        assertEquals(720, ambas[0].height)
        assertEquals(hd, ambas[0].videoUrl)
        assertEquals("SD", ambas[1].label)
        assertEquals(480, ambas[1].height)
        assertEquals(sd, ambas[1].videoUrl)

        val soloSd = buildTikTokQualities(sd, null)
        assertEquals(1, soloSd.size)
        assertEquals("SD", soloSd[0].label)
        assertEquals(sd, soloSd[0].videoUrl)

        val soloHd = buildTikTokQualities(null, hd)
        assertEquals(1, soloHd.size)
        assertEquals("HD", soloHd[0].label)
        assertEquals(hd, soloHd[0].videoUrl)

        val vacia = buildTikTokQualities(null, null)
        assertTrue(vacia.isEmpty())

        // Sin duplicados cuando sd == hd.
        val sinDuplicados = buildTikTokQualities(sd, sd)
        assertEquals(1, sinDuplicados.size)
    }

    @Test
    fun servicioVacioSeConsideraOcupado() {
        assertTrue(SsstikRepository.isServiceUnavailable(""))
        assertTrue(SsstikRepository.isServiceUnavailable("   "))
    }

    @Test
    fun mensajeRateLimitSeConsideraOcupado() {
        assertTrue(SsstikRepository.isServiceUnavailable("<html>Too Many Requests</html>"))
        assertTrue(SsstikRepository.isServiceUnavailable("rate limit exceeded"))
        assertTrue(SsstikRepository.isServiceUnavailable("Service Temporarily Unavailable"))
    }

    @Test
    fun htmlConMediosNoSeConsideraOcupado() {
        val html = """
            <div class="result_viewer">
              <a href="https://tikcdn.io/ssstik/123?st=x&e=1" class="download_link">Video</a>
            </div>
        """.trimIndent()
        assertFalse(SsstikRepository.isServiceUnavailable(html))
    }
}
