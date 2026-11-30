package com.tiktokdownloader.app

import com.tiktokdownloader.app.data.ANDROID_VR_PROFILE
import com.tiktokdownloader.app.data.IOS_PROFILE
import com.tiktokdownloader.app.data.InnertubeFormat
import com.tiktokdownloader.app.data.InnertubePlayerResult
import com.tiktokdownloader.app.data.InnertubeProfile
import com.tiktokdownloader.app.data.VerificationRequiredException
import com.tiktokdownloader.app.data.YouTubeResolver
import com.tiktokdownloader.app.data.youtubeVideoId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class YouTubeResolverTest {

    private val progressiveMime = "video/mp4; codecs=\"avc1.42001E, mp4a.40.2\""
    private val audioMime = "audio/mp4; codecs=\"mp4a.40.2\""

    private fun format(
        url: String,
        mimeType: String = progressiveMime,
        height: Int = 0,
        audioBitrate: Int = 0,
        progressive: Boolean = true
    ) = InnertubeFormat(
        itag = 18,
        url = url,
        mimeType = mimeType,
        qualityLabel = if (height > 0) "${height}p" else "",
        width = 0,
        height = height,
        contentLength = 1_000L,
        audioBitrate = audioBitrate,
        audioQuality = "AUDIO_QUALITY_MEDIUM",
        progressive = progressive
    )

    private fun player(
        formats: List<InnertubeFormat>,
        title: String = "Demo",
        durationSeconds: Long = 213L
    ) = InnertubePlayerResult(title, durationSeconds, formats)

    @Test
    fun eligeProgresivoConAudioYElMejorStreamAac() = runBlocking {
        val high = TestUrls.googleVideo("v/360.mp4")
        val low = TestUrls.googleVideo("v/240.mp4")
        val audio = TestUrls.googleVideo("a/140.m4a")
        val calls = mutableListOf<InnertubeProfile>()
        val resolver = YouTubeResolver(playerCall = { _, profile ->
            calls += profile
            when (profile) {
                ANDROID_VR_PROFILE -> player(
                    listOf(format(high, height = 360), format(low, height = 240))
                )
                IOS_PROFILE -> player(
                    listOf(
                        format(TestUrls.googleVideo("a/140-low.m4a"), audioMime, audioBitrate = 64, progressive = false),
                        format(audio, audioMime, audioBitrate = 128, progressive = false),
                        format(
                            TestUrls.googleVideo("a/251.webm"),
                            "audio/webm; codecs=\"opus\"",
                            audioBitrate = 256,
                            progressive = false
                        )
                    )
                )
                else -> player(emptyList())
            }
        })

        val media = resolver.resolve(TestUrls.youtubeWatch)

        assertEquals(high, media.videoUrl)
        assertEquals(low, media.previewUrl)
        assertEquals(audio, media.mp3Url)
        assertEquals("m4a", media.audioExtension)
        assertEquals("Demo", media.title)
        assertEquals("3:33", media.duration)
        assertEquals(listOf(ANDROID_VR_PROFILE, IOS_PROFILE), calls)
    }

    @Test
    fun elFalloDelAudioNoRompeLaDescargaDelVideo() = runBlocking {
        val video = TestUrls.googleVideo("v/360.mp4")
        val resolver = YouTubeResolver(playerCall = { _, profile ->
            if (profile == ANDROID_VR_PROFILE) {
                player(listOf(format(video, height = 360)))
            } else {
                throw IOException("Audio no disponible")
            }
        })

        val media = resolver.resolve(TestUrls.youtubeWatch)

        assertEquals(video, media.videoUrl)
        assertEquals(video, media.previewUrl)
        assertNull(media.mp3Url)
    }

    @Test
    fun laVerificacionDelAudioSePropaga() {
        val resolver = YouTubeResolver(playerCall = { _, profile ->
            if (profile == ANDROID_VR_PROFILE) {
                player(listOf(format(TestUrls.googleVideo("v/360.mp4"), height = 360)))
            } else {
                throw VerificationRequiredException()
            }
        })

        assertThrows(VerificationRequiredException::class.java) {
            runBlocking { resolver.resolve(TestUrls.youtubeWatch) }
        }
    }

    @Test
    fun extraeElIdentificadorEnWatchShortsYoutuBe() {
        assertEquals(TestUrls.youtubeId, youtubeVideoId(TestUrls.youtubeWatch))
        assertEquals(TestUrls.youtubeId, youtubeVideoId(TestUrls.youtubeRoot))
        assertEquals(TestUrls.youtubeId, youtubeVideoId(TestUrls.youtubeShort))
        assertEquals(TestUrls.youtubeId, youtubeVideoId(TestUrls.youtubeShorts))
        assertNull(youtubeVideoId(TestUrls.youtubeWatch.replace(TestUrls.youtubeId, "abc")))
    }

    @Test
    fun rechazaUnEnlaceFinalFueraDeLaListaBlanca() {
        val resolver = YouTubeResolver(playerCall = { _, _ ->
            player(listOf(format(TestUrls.forbidden("v.mp4"), height = 360)))
        })

        val error = assertThrows(IOException::class.java) {
            runBlocking { resolver.resolve(TestUrls.youtubeWatch) }
        }
        assertTrue(error.message.orEmpty().contains("host permitido"))
    }

    @Test
    fun sinFormatoProgresivoFallaConUnMensajeClaro() {
        val resolver = YouTubeResolver(playerCall = { _, _ ->
            player(listOf(format(TestUrls.googleVideo("a/140.m4a"), audioMime, progressive = false)))
        })

        val error = assertThrows(IOException::class.java) {
            runBlocking { resolver.resolve(TestUrls.youtubeWatch) }
        }
        assertTrue(error.message.orEmpty().contains("MP4 con audio"))
    }
}
