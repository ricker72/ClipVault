package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.ANDROID_PROFILE
import io.github.ricker72.clipvault.data.InnertubeFormat
import io.github.ricker72.clipvault.data.InnertubePlayerResult
import io.github.ricker72.clipvault.data.InnertubeProfile
import io.github.ricker72.clipvault.data.LocalizedException
import io.github.ricker72.clipvault.data.VISIONOS_PROFILE
import io.github.ricker72.clipvault.data.VerificationRequiredException
import io.github.ricker72.clipvault.data.YouTubeResolver
import io.github.ricker72.clipvault.data.youtubeVideoId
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
        width: Int = 0,
        height: Int = 0,
        audioBitrate: Int = 0,
        progressive: Boolean = true,
        bitrate: Int = 0,
        contentLength: Long = 1_000L
    ) = InnertubeFormat(
        itag = 18,
        url = url,
        mimeType = mimeType,
        qualityLabel = if (height > 0) "${height}p" else "",
        width = width,
        height = height,
        contentLength = contentLength,
        audioBitrate = audioBitrate,
        audioQuality = "AUDIO_QUALITY_MEDIUM",
        progressive = progressive,
        bitrate = bitrate
    )

    private fun player(
        formats: List<InnertubeFormat>,
        title: String = "Demo",
        durationSeconds: Long = 213L
    ) = InnertubePlayerResult(title, durationSeconds, formats)

    @Test
    fun exponeCalidadesAdaptativasHdYUsaProgresivoComoPreview() = runBlocking {
        val progressive360 = TestUrls.googleVideo("v/18.mp4")
        val audio = TestUrls.googleVideo("a/140.m4a")
        val v1080 = TestUrls.googleVideo("v/137.mp4")
        val v720 = TestUrls.googleVideo("v/136.mp4")
        val v480 = TestUrls.googleVideo("v/135.mp4")
        val calls = mutableListOf<InnertubeProfile>()
        val resolver = YouTubeResolver(playerCall = { _, profile ->
            calls += profile
            player(
                listOf(
                    format(progressive360, width = 640, height = 360),
                    format(v1080, progressiveMime, width = 1920, height = 1080, progressive = false, bitrate = 4_000_000),
                    format(v720, progressiveMime, height = 720, progressive = false, bitrate = 2_000_000),
                    format(v480, progressiveMime, height = 480, progressive = false, bitrate = 1_000_000),
                    format(audio, audioMime, audioBitrate = 128, progressive = false)
                )
            )
        })

        val media = resolver.resolve(TestUrls.youtubeWatch)

        assertEquals(progressive360, media.videoUrl)
        assertEquals(progressive360, media.previewUrl)
        assertEquals(audio, media.mp3Url)
        assertEquals("m4a", media.audioExtension)
        assertEquals(listOf("1080p", "720p", "480p", "360p"), media.videoQualities.map { it.label })
        assertTrue(media.videoQualities.first { it.label == "1080p" }.requiresMux)
        assertEquals(v1080, media.videoQualities.first { it.label == "1080p" }.videoUrl)
        assertEquals(audio, media.videoQualities.first { it.label == "1080p" }.audioUrl)
        assertEquals(progressive360, media.videoQualities.first { it.label == "360p" }.videoUrl)
        assertNull(media.videoQualities.first { it.label == "360p" }.audioUrl)
        assertEquals(640, media.videoWidth)
        assertEquals(360, media.videoHeight)
        assertEquals(640f / 360f, media.aspectRatio!!, 0.0001f)
        assertEquals(listOf(ANDROID_PROFILE, VISIONOS_PROFILE), calls)
    }

    @Test
    fun prefiereLasPistasAdaptativasDelPerfilVisionos() = runBlocking {
        val android360 = TestUrls.googleVideo("v/android-18.mp4")
        val android720 = TestUrls.googleVideo("v/android-136.mp4")
        val visionos1080 = TestUrls.googleVideo("v/visionos-137.mp4")
        val visionosAudio = TestUrls.googleVideo("a/visionos-140.m4a")
        val resolver = YouTubeResolver(playerCall = { _, profile ->
            if (profile == VISIONOS_PROFILE) {
                player(
                    listOf(
                        format(visionos1080, height = 1080, progressive = false),
                        format(visionosAudio, audioMime, audioBitrate = 128, progressive = false)
                    )
                )
            } else {
                player(
                    listOf(
                        format(android360, height = 360),
                        format(android720, height = 720, progressive = false)
                    )
                )
            }
        })

        val media = resolver.resolve(TestUrls.youtubeWatch)

        assertEquals(android360, media.videoUrl)
        assertEquals(android360, media.previewUrl)
        assertEquals(listOf("1080p", "360p"), media.videoQualities.map { it.label })
        assertEquals(visionos1080, media.videoQualities.first { it.label == "1080p" }.videoUrl)
        assertEquals(visionosAudio, media.videoQualities.first { it.label == "1080p" }.audioUrl)
        assertEquals(visionosAudio, media.mp3Url)
    }

    @Test
    fun siFallaVisionosMantieneSoloCalidadesProgresivas() = runBlocking {
        val video = TestUrls.googleVideo("v/360.mp4")
        val hd = TestUrls.googleVideo("v/137.mp4")
        var invocation = 0
        val resolver = YouTubeResolver(playerCall = { _, _ ->
            invocation++
            if (invocation == 1) player(listOf(format(video, height = 360), format(hd, height = 1080, progressive = false)))
            else throw IOException("Audio no disponible")
        })

        val media = resolver.resolve(TestUrls.youtubeWatch)

        assertEquals(video, media.videoUrl)
        assertNull(media.mp3Url)
        assertEquals(listOf("360p"), media.videoQualities.map { it.label })
        assertTrue(media.videoQualities.none { it.requiresMux })
    }

    @Test
    fun laVerificacionDeVisionosSePropaga() {
        var invocation = 0
        val resolver = YouTubeResolver(playerCall = { _, _ ->
            invocation++
            if (invocation == 1) player(listOf(format(TestUrls.googleVideo("v/360.mp4"), height = 360)))
            else throw VerificationRequiredException()
        })

        assertThrows(VerificationRequiredException::class.java) {
            runBlocking { resolver.resolve(TestUrls.youtubeWatch) }
        }
    }

    @Test
    fun descartaCodecsNoCompatiblesConMp4() = runBlocking {
        val video = TestUrls.googleVideo("v/360.mp4")
        val audio = TestUrls.googleVideo("a/140.m4a")
        val bad = TestUrls.googleVideo("v/av1.mp4")
        val resolver = YouTubeResolver(playerCall = { _, _ ->
            player(
                listOf(
                    format(video, height = 360),
                    format(audio, audioMime, audioBitrate = 128, progressive = false),
                    format(bad, "video/mp4; codecs=\"av01.0.08M.08\"", height = 1080, progressive = false)
                )
            )
        })

        val media = resolver.resolve(TestUrls.youtubeWatch)

        assertTrue(media.videoQualities.none { it.videoUrl == bad })
        assertEquals(listOf("360p"), media.videoQualities.map { it.label })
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
        assertTrue(error is LocalizedException)
        assertEquals(R.string.error_youtube_download_host, (error as LocalizedException).messageRes)
    }

    @Test
    fun sinFormatoProgresivoUsaAdaptativoSiHayAudio() = runBlocking {
        val audio = TestUrls.googleVideo("a/140.m4a")
        val hd = TestUrls.googleVideo("v/137.mp4")
        val resolver = YouTubeResolver(playerCall = { _, _ ->
            player(
                listOf(
                    format(hd, height = 1080, progressive = false),
                    format(audio, audioMime, audioBitrate = 128, progressive = false)
                )
            )
        })

        val media = resolver.resolve(TestUrls.youtubeWatch)

        assertNull(media.videoUrl)
        assertEquals(hd, media.previewUrl)
        assertEquals(listOf("1080p"), media.videoQualities.map { it.label })
        assertTrue(media.videoQualities.single().requiresMux)
    }

    @Test
    fun sinAudioFallaCuandoSoloHayAdaptativos() {
        val resolver = YouTubeResolver(playerCall = { _, _ ->
            player(listOf(format(TestUrls.googleVideo("v/137.mp4"), height = 1080, progressive = false)))
        })

        val error = assertThrows(IOException::class.java) {
            runBlocking { resolver.resolve(TestUrls.youtubeWatch) }
        }
        assertTrue(error is LocalizedException)
        assertEquals(R.string.error_youtube_no_audio, (error as LocalizedException).messageRes)
    }
}
