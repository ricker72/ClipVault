package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.HTTPS_PREFIX
import io.github.ricker72.clipvault.data.decodeObfuscated
import io.github.ricker72.clipvault.data.jsonStringArray
import io.github.ricker72.clipvault.data.parseFacebookNativePage
import io.github.ricker72.clipvault.data.parseTikTokNativePage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeParsingTest {

    private fun tiktokPage(): String {
        val hd = TestUrls.jsonEscaped(TestUrls.cdn("video/hd.mp4"))
        val sd = TestUrls.jsonEscaped(TestUrls.cdn("video/sd.mp4"))
        val cover = TestUrls.jsonEscaped(TestUrls.cdn("img/cover.jpg"))
        val audio = TestUrls.jsonEscaped(TestUrls.cdn("music/song.mp3"))
        return """
            <html><head><title>TikTok</title></head><body>
            <script id="__UNIVERSAL_DATA_FOR_REHYDRATION__" type="application/json">
            {"__DEFAULT_SCOPE__":{"webapp.video-detail":{"statusCode":0,"itemInfo":{"itemStruct":{
              "id":"123",
              "desc":"Gato bailando",
              "author":{"uniqueId":"gato","nickname":"El Gato"},
              "video":{
                "duration":31,
                "width":1080,
                "height":1920,
                "cover":"$cover",
                "playAddr":"$sd",
                "downloadAddr":"$sd",
                "bitrateInfo":[
                  {"CodecType":"h264","Geom":{"Width":1080,"Height":1920},"PlayAddr":{"UrlList":["$hd"]}},
                  {"CodecType":"h264","Geom":{"Width":720,"Height":1280},"PlayAddr":{"UrlList":["$sd"]}}
                ]
              },
              "music":{"playUrl":"$audio"}
            }}}}}}
            </script>
            </body></html>
        """.trimIndent()
    }

    @Test
    fun tiktokExtraeVideoCalidadesAudioYTitulo() {
        val media = parseTikTokNativePage(tiktokPage())

        assertEquals("Gato bailando", media.title)
        assertEquals("gato", media.author)
        assertEquals("0:31", media.duration)
        assertEquals(TestUrls.cdn("video/hd.mp4"), media.videoUrl)
        assertEquals(TestUrls.cdn("music/song.mp3"), media.mp3Url)
        assertEquals("mp3", media.audioExtension)
        assertEquals(TestUrls.cdn("img/cover.jpg"), media.posterUrl)
        assertEquals(1080, media.videoWidth)
        assertEquals(1920, media.videoHeight)
        assertEquals(1080f / 1920f, media.aspectRatio ?: 0f, 0.0001f)
        assertEquals(listOf("1080p", "720p"), media.videoQualities.map { it.label })
        assertEquals(listOf(1080, 720), media.videoQualities.map { it.height })
    }

    @Test
    fun tiktokAceptaPaginasSinElScriptDeHidratacion() {
        val page = tiktokPage().replace(
            "<script id=\"__UNIVERSAL_DATA_FOR_REHYDRATION__\" type=\"application/json\">",
            "<script type=\"application/json\">"
        )

        val media = parseTikTokNativePage(page)

        assertTrue(media.hasVideo)
        assertEquals(TestUrls.cdn("video/hd.mp4"), media.videoUrl)
    }

    @Test
    fun tiktokExtraeCarruselDeImagenesSinVideo() {
        val first = TestUrls.jsonEscaped(TestUrls.cdn("img/one.jpg"))
        val second = TestUrls.jsonEscaped(TestUrls.cdn("img/two.jpg"))
        val page = """
            <html><body>
            <script type="application/json">
            {"itemStruct":{"desc":"Fotos","video":{"height":1920,"width":1080},
            "imagePost":{"images":[
              {"imageURL":{"urlList":["$first"]}},
              {"imageURL":{"urlList":["$second"]}}
            ]}}}
            </script>
            </body></html>
        """.trimIndent()

        val media = parseTikTokNativePage(page)

        assertFalse(media.hasVideo)
        assertTrue(media.hasImages)
        assertEquals(listOf(TestUrls.cdn("img/one.jpg"), TestUrls.cdn("img/two.jpg")), media.imageUrls)
        assertEquals(TestUrls.cdn("img/one.jpg"), media.posterUrl)
    }

    @Test
    fun tiktokSeleccionaLaVarianteDeImagenConMayorResolucion() {
        val low = TestUrls.jsonEscaped(TestUrls.cdn("img/photo~tplv-photomode-image:300:533.jpeg"))
        val high = TestUrls.jsonEscaped(TestUrls.cdn("img/photo~tplv-photomode-image:1080:1920.jpeg"))
        val second = TestUrls.jsonEscaped(TestUrls.cdn("img/second.jpeg"))
        val page = """
            <script type="application/json">
            {"itemStruct":{"desc":"Slideshow","imagePost":{"images":[
              {"imageURL":{"urlList":["$low","$high"]}},
              {"imageURL":{"urlList":["$second"]}}
            ]}}}
            </script>
        """.trimIndent()

        val media = parseTikTokNativePage(page)

        assertEquals(
            listOf(
                TestUrls.cdn("img/photo~tplv-photomode-image:1080:1920.jpeg"),
                TestUrls.cdn("img/second.jpeg")
            ),
            media.imageUrls
        )
    }

    @Test
    fun tiktokConservaImagenesDeLosCdnNuevos() {
        val usHost = decodeObfuscated("cDE2LnRpa3Rva2Nkbi11cy5jb20=")
        val vHost = decodeObfuscated("djE2LnRpa3Rva3YuY29t")
        val first = HTTPS_PREFIX + usHost + "/img/one.jpg"
        val second = HTTPS_PREFIX + vHost + "/img/two.jpg"
        val page = """
            <html><body>
            <script type="application/json">
            {"itemStruct":{"desc":"Fotos","imagePost":{"images":[
              {"imageURL":{"urlList":["$first"]}},
              {"imageURL":{"urlList":["$second"]}}
            ]}}}
            </script>
            </body></html>
        """.trimIndent()

        val media = parseTikTokNativePage(page)

        assertEquals(listOf(first, second), media.imageUrls)
    }

    @Test
    fun tiktokSoloAudioSigueSiendoUtilizable() {
        val audio = TestUrls.jsonEscaped(TestUrls.cdn("music/song.m4a"))
        val page = """
            <html><body>
            <script type="application/json">
            {"itemStruct":{"desc":"Audio","music":{"playUrl":"$audio"}}}
            </script>
            </body></html>
        """.trimIndent()

        val media = parseTikTokNativePage(page)

        assertFalse(media.hasVideo)
        assertFalse(media.hasImages)
        assertTrue(media.hasAudio)
        assertEquals(TestUrls.cdn("music/song.m4a"), media.mp3Url)
    }

    @Test
    fun tiktokDescartaImagenesDeHostsNoPermitidos() {
        val forbidden = TestUrls.forbidden("img/evil.jpg")
        val allowed = TestUrls.cdn("img/ok.jpg")
        val page = """
            <html><body>
            <script type="application/json">
            {"itemStruct":{"desc":"Fotos","imagePost":{"images":[
              {"imageURL":{"urlList":["$forbidden","$allowed"]}}
            ]}}}
            </script>
            </body></html>
        """.trimIndent()

        val media = parseTikTokNativePage(page)

        assertEquals(listOf(allowed), media.imageUrls)
    }

    @Test
    fun tiktokSinMediosNoEsUtilizable() {
        val media = parseTikTokNativePage("<html><body>sin datos</body></html>")

        assertFalse(media.hasVideo)
        assertFalse(media.hasImages)
        assertFalse(media.hasAudio)
    }

    @Test
    fun facebookExtraeHdSdCaratulaYTitulo() {
        val hd = TestUrls.fbImage("video/hd.mp4")
        val sd = TestUrls.fbImage("video/sd.mp4")
        val cover = TestUrls.fbImage("cover.jpg")
        val page = """
            <html><head>
            <meta property="og:title" content="Video público">
            <meta property="og:image" content="$cover">
            <meta property="og:video" content="$sd">
            </head><body>
            <script>{"playable_url":"${TestUrls.jsonEscaped(sd)}","playable_url_quality_hd":"${TestUrls.jsonEscaped(hd)}","thumbnail_url":"${TestUrls.jsonEscaped(cover)}","video_width":1080,"video_height":1920}</script>
            </body></html>
        """.trimIndent()

        val media = parseFacebookNativePage(page)

        assertEquals("Video público", media.title)
        assertEquals(hd, media.videoUrl)
        // La vista previa usa la mejor calidad completa, no la versión SD.
        assertEquals(hd, media.previewUrl)
        assertEquals(cover, media.posterUrl)
        assertEquals(listOf("HD", "SD"), media.videoQualities.map { it.label })
        assertEquals(listOf(hd, sd), media.videoQualities.map { it.videoUrl })
        assertEquals(1080, media.videoWidth)
        assertEquals(1920, media.videoHeight)
        assertEquals(1080f / 1920f, media.aspectRatio!!, 0.0001f)
    }

    @Test
    fun facebookPrefiereLaDescripcionAlTituloConReacciones() {
        val page = """
            <html><head>
            <meta property="og:title" content="219 reacciones &#xb7; 11 veces compartido | Texto limpio | Autor">
            <meta property="og:description" content="Texto limpio">
            <meta property="og:video" content="${TestUrls.fbImage("video/og.mp4")}">
            </head></html>
        """.trimIndent()

        val media = parseFacebookNativePage(page)

        assertEquals("Texto limpio", media.title)
    }

    @Test
    fun facebookDecodificaEntidadesNumericasDelTitulo() {
        val page = """
            <html><head>
            <meta property="og:title" content="&#x1F4DA; Libro &#233;xito">
            </head></html>
        """.trimIndent()

        val media = parseFacebookNativePage(page)

        assertEquals("\uD83D\uDCDA Libro éxito", media.title)
    }

    @Test
    fun facebookDecodificaAmpersandEnLaUrlDelVideo() {
        val video = TestUrls.fbImage("video/og.mp4") + "?a=1&amp;b=2"
        val page = """<html><head><meta property="og:video" content="$video"></head></html>"""

        val media = parseFacebookNativePage(page)

        assertEquals(TestUrls.fbImage("video/og.mp4") + "?a=1&b=2", media.videoUrl)
    }

    @Test
    fun facebookUsaOgVideoCuandoNoHayPlayableUrl() {
        val video = TestUrls.fbImage("video/og.mp4")
        val page = """<html><head><meta property="og:video" content="$video"></head></html>"""

        val media = parseFacebookNativePage(page)

        assertEquals(video, media.videoUrl)
    }

    @Test
    fun facebookDescartaHostsNoPermitidos() {
        val forbidden = TestUrls.forbidden("video/hd.mp4")
        val page = """
            <html><head>
            <meta property="og:video" content="$forbidden">
            </head><body>{"playable_url":"$forbidden"}</body></html>
        """.trimIndent()

        val media = parseFacebookNativePage(page)

        assertFalse(media.hasVideo)
        assertNull(media.videoUrl)
    }

    @Test
    fun elHelperDeArraysDecodificaEscapes() {
        val array = """{"urlList":["${TestUrls.jsonEscaped(TestUrls.cdn("a/one.jpg"))}"]}"""

        assertEquals(listOf(TestUrls.cdn("a/one.jpg")), jsonStringArray(array, "urlList"))
        assertEquals(emptyList<String>(), jsonStringArray(array, "missing"))
    }

    private fun tiktokApiDataPage(): String {
        val cover = TestUrls.jsonEscaped(TestUrls.cdn("img/cover.jpg"))
        val playAddr = TestUrls.jsonEscaped(TestUrls.cdn("video/play.mp4"))
        val downloadAddr = TestUrls.jsonEscaped(TestUrls.cdn("video/download.mp4"))
        val audio = TestUrls.jsonEscaped(TestUrls.cdn("music/song.mp3"))
        return """
            <html><head></head><body>
            <script id="api-data" type="application/json">
            {"videoDetail":{"statusCode":0,"statusMessage":"","itemInfo":{"itemStruct":{
              "id":"123",
              "desc":"Gato bailando",
              "createTime":"1538248586",
              "author":{"uniqueId":"gato","nickname":"El Gato"},
              "video":{
                "id":"123",
                "height":960,
                "width":540,
                "duration":15,
                "cover":"$cover",
                "originCover":"$cover",
                "dynamicCover":"$cover",
                "playAddr":"$playAddr",
                "downloadAddr":"$downloadAddr"
              },
              "music":{"playUrl":"$audio"}
            }}}}}
            </script>
            </body></html>
        """.trimIndent()
    }

    private fun tiktokApiDataPageNoMedia(): String = """
        <html><body>
        <script id="api-data" type="application/json">
        {"videoDetail":{"statusCode":10204,"statusMessage":"","extra_info":{"web_visit_cnt_more_than_3":"0"}}}
        </script>
        </body></html>
    """.trimIndent()

    @Test
    fun tiktokExtraeDelScriptApiDataFormatoActual() {
        val media = parseTikTokNativePage(tiktokApiDataPage())

        assertEquals("Gato bailando", media.title)
        assertEquals("gato", media.author)
        assertEquals("0:15", media.duration)
        assertEquals(TestUrls.cdn("video/play.mp4"), media.videoUrl)
        assertEquals(TestUrls.cdn("music/song.mp3"), media.mp3Url)
        assertEquals(TestUrls.cdn("img/cover.jpg"), media.posterUrl)
        assertEquals(listOf("540p"), media.videoQualities.map { it.label })
        assertEquals(listOf(540), media.videoQualities.map { it.height })
        assertTrue(media.hasVideo)
        assertTrue(media.hasAudio)
        assertFalse(media.hasImages)
    }

    @Test
    fun tiktokNoUsaDownloadAddrCuandoNoHayUnaFuenteDeReproduccionLimpia() {
        val page = tiktokApiDataPage().replace(
            Regex(""""playAddr":"[^"]+",?"""),
            ""
        )

        val media = parseTikTokNativePage(page)

        assertFalse(media.hasVideo)
        assertFalse(media.hasAudio)
        assertNull(media.videoUrl)
    }

    @Test
    fun tiktokEligeElMayorBitrateEntreVariantesDeLaMismaResolucion() {
        val lower = TestUrls.jsonEscaped(TestUrls.cdn("video/1080-low.mp4"))
        val higher = TestUrls.jsonEscaped(TestUrls.cdn("video/1080-high.mp4"))
        val page = """
            <script type="application/json">
            {"itemStruct":{"desc":"HD","video":{"width":1080,"height":1920,"bitrateInfo":[
              {"CodecType":"h264","Bitrate":1400000,"Geom":{"Width":1080,"Height":1920},
               "PlayAddr":{"UrlList":["$lower"],"DataSize":1800000}},
              {"CodecType":"h264","Bitrate":4200000,"Geom":{"Width":1080,"Height":1920},
               "PlayAddr":{"UrlList":["$higher"],"DataSize":5400000}}
            ]}}}
            </script>
        """.trimIndent()

        val media = parseTikTokNativePage(page)

        assertEquals(TestUrls.cdn("video/1080-high.mp4"), media.videoUrl)
        assertEquals(listOf("1080p"), media.videoQualities.map { it.label })
        assertEquals(5_400_000L, media.videoQualities.single().sizeBytes)
    }

    @Test
    fun tiktokPrefiereH264SobreH265EnLaMismaResolucion() {
        val h265 = TestUrls.jsonEscaped(TestUrls.cdn("video/1080-h265-high-bitrate.mp4"))
        val h264 = TestUrls.jsonEscaped(TestUrls.cdn("video/1080-h264.mp4"))
        val page = """
            <script type="application/json">
            {"itemStruct":{"video":{"bitrateInfo":[
              {"CodecType":"h265","Bitrate":8500000,"Geom":{"Width":1080,"Height":1920},
               "PlayAddr":{"UrlList":["$h265"]}},
              {"CodecType":"h264","Bitrate":1800000,"Geom":{"Width":1080,"Height":1920},
               "PlayAddr":{"UrlList":["$h264"]}}
            ]}}}
            </script>
        """.trimIndent()

        val media = parseTikTokNativePage(page)

        assertEquals(TestUrls.cdn("video/1080-h264.mp4"), media.videoUrl)
        assertEquals(1, media.videoQualities.size)
    }

    @Test
    fun tiktokIncluyePlayAddrSiOfreceMayorResolucionQueBitrateInfo() {
        val direct = TestUrls.jsonEscaped(TestUrls.cdn("video/1440-direct.mp4"))
        val lower = TestUrls.jsonEscaped(TestUrls.cdn("video/1080-bitrate.mp4"))
        val page = """
            <script type="application/json">
            {"itemStruct":{"video":{
              "width":1440,"height":2560,"playAddr":"$direct",
              "bitrateInfo":[
                {"CodecType":"h264","Geom":{"Width":1080,"Height":1920},
                 "PlayAddr":{"UrlList":["$lower"]}}
              ]
            }}}
            </script>
        """.trimIndent()

        val media = parseTikTokNativePage(page)

        assertEquals(TestUrls.cdn("video/1440-direct.mp4"), media.videoUrl)
        assertEquals(listOf(1440, 1080), media.videoQualities.map { it.height })
    }

    @Test
    fun tiktokLeeResolucionYBitrateDesdeUrlKeySiFaltaGeometria() {
        val url = TestUrls.jsonEscaped(TestUrls.cdn("video/url-key-1080.mp4"))
        val page = """
            <script type="application/json">
            {"itemStruct":{"video":{"bitrateInfo":[
              {"PlayAddr":{
                "UrlKey":"v09044f400f00_h264_1080p_4200000",
                "UrlList":["$url"],
                "DataSize":5600000
              }}
            ]}}}
            </script>
        """.trimIndent()

        val media = parseTikTokNativePage(page)

        assertEquals(TestUrls.cdn("video/url-key-1080.mp4"), media.videoUrl)
        assertEquals(listOf("1080p"), media.videoQualities.map { it.label })
        assertEquals(5_600_000L, media.videoQualities.single().sizeBytes)
    }

    @Test
    fun tiktokOmiteElCodecBytevc2NoReproducible() {
        val unplayable = TestUrls.jsonEscaped(TestUrls.cdn("video/2160-bytevc2.mp4"))
        val playable = TestUrls.jsonEscaped(TestUrls.cdn("video/1080-h264.mp4"))
        val page = """
            <script type="application/json">
            {"itemStruct":{"video":{"width":1080,"height":1920,"bitrateInfo":[
              {"CodecType":"bytevc2","Geom":{"Width":2160,"Height":3840},
               "PlayAddr":{"UrlList":["$unplayable"]}},
              {"CodecType":"h264","Geom":{"Width":1080,"Height":1920},
               "PlayAddr":{"UrlList":["$playable"]}}
            ]}}}
            </script>
        """.trimIndent()

        val media = parseTikTokNativePage(page)

        assertEquals(TestUrls.cdn("video/1080-h264.mp4"), media.videoUrl)
        assertEquals(listOf(1080), media.videoQualities.map { it.height })
    }

    @Test
    fun tiktokApiDataSinItemStructNoEsUtilizable() {
        val media = parseTikTokNativePage(tiktokApiDataPageNoMedia())

        assertFalse(media.hasVideo)
        assertFalse(media.hasAudio)
        assertFalse(media.hasImages)
    }

    @Test
    fun tiktokApiDataTienePrioridadSobreRehydration() {
        val rehy = tiktokPage()
        val api = tiktokApiDataPage()
        val html = "$rehy\n$api"

        val media = parseTikTokNativePage(html)

        // api-data se lee primero y usa su playAddr limpio, no downloadAddr ni la rehidratación.
        assertEquals(TestUrls.cdn("video/play.mp4"), media.videoUrl)
        assertEquals(listOf("540p"), media.videoQualities.map { it.label })
    }
}
