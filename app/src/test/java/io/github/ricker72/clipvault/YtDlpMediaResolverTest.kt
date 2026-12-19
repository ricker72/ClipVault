package io.github.ricker72.clipvault

import io.github.ricker72.clipvault.data.Platform
import io.github.ricker72.clipvault.data.YtDlpFormat
import io.github.ricker72.clipvault.data.selectYtDlpVideoFormats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YtDlpMediaResolverTest {

    @Test
    fun tiktokExcluyeDescargaMarcadaYEligeLaMejorVarianteLimpia() {
        val formats = listOf(
            format("download", 1080, 9200, "watermarked", "h264", -2),
            format("play_addr", 1080, 3200, "Direct video", "h264", -1),
            format("bitrate_1080", 1080, 4800, "Playback video", "h264", -1),
            format("bitrate_720", 720, 2100, "Playback video", "h264", -1),
            format("bitrate_2160", 2160, 12000, "UNPLAYABLE", "bytevc2", -1)
        )

        val selected = selectYtDlpVideoFormats(formats, Platform.TIKTOK)

        assertEquals(listOf("bitrate_1080", "bitrate_720"), selected.map { it.formatId })
        assertEquals(listOf(1080, 720), selected.map { it.height })
        assertTrue(selected.none { it.formatId == "download" || it.vcodec == "bytevc2" })
    }

    @Test
    fun tiktokNoDevuelveVideoCuandoSoloHayFormatoMarcado() {
        val formats = listOf(
            format("download", 1080, 9200, "watermarked", "h264", -2),
            format("download_addr", 720, 2000, "Playback video", "h264", -2)
        )

        val selected = selectYtDlpVideoFormats(formats, Platform.TIKTOK)

        assertTrue(selected.isEmpty())
    }

    @Test
    fun otrosServiciosConservanLaSeleccionDeFormatosExistente() {
        val markedName = format("download", 1080, 5000, "watermarked", "h264", -2)
        val lower = format("play", 720, 2500, "Playback video", "h264", -1)

        val selected = selectYtDlpVideoFormats(
            listOf(lower, markedName),
            Platform.FACEBOOK
        )

        assertEquals(listOf("download", "play"), selected.map { it.formatId })
    }

    private fun format(
        id: String,
        height: Int,
        bitrate: Long,
        note: String,
        codec: String,
        preference: Int
    ) = YtDlpFormat(
        formatId = id,
        ext = "mp4",
        url = "https://v16.tiktokcdn.com/video/$id.mp4",
        vcodec = codec,
        acodec = "aac",
        height = height,
        width = height * 9 / 16,
        filesize = bitrate * 1000,
        tbr = bitrate,
        fps = 30,
        formatNote = note,
        preference = preference
    )
}
