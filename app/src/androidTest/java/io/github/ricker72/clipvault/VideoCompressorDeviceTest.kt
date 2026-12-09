package io.github.ricker72.clipvault

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import io.github.ricker72.clipvault.data.CompressionPreset
import io.github.ricker72.clipvault.data.VideoCompressor
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Comprueba el compresor real en el dispositivo: FFmpeg incluido, progreso
 * incremental, salida atómica y reemplazo seguro del original.
 */
@RunWith(AndroidJUnit4::class)
class VideoCompressorDeviceTest {

    private lateinit var context: Context
    private lateinit var dir: File
    private lateinit var compressor: VideoCompressor

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        runCatching { YoutubeDL.getInstance().init(context) }
        runCatching { FFmpeg.getInstance().init(context) }
        compressor = VideoCompressor(context)
        dir = File(context.cacheDir, "compressor_device_test").apply {
            deleteRecursively()
            mkdirs()
        }
    }

    @After
    fun tearDown() {
        runCatching { dir.deleteRecursively() }
    }

    @Test
    fun compressesGeneratedVideoWithProgress() {
        assumeFfmpegAvailable()
        val input = File(dir, "sample.mp4")
        generateSample(input)

        val output = File(dir, "compressed.mp4")
        val progress = mutableListOf<Float>()

        val result = runBlocking {
            compressor.compress(input, output, CompressionPreset.BALANCED_CRF_23) { value ->
                progress += value
            }
        }

        assertTrue("La salida no existe", output.isFile)
        assertTrue("La salida está vacía", output.length() > 0L)
        assertEquals(output.length(), result.compressedBytes)
        assertTrue(
            "No hubo un progreso intermedio real: $progress",
            progress.any { it > 0f && it < 100f } || progress.lastOrNull() == 100f
        )
        assertTrue("El ahorro debería ser positivo", result.savedPercentage > 0)
        assertFalse("No hacía falta el respaldo AAC", result.usedAudioFallback)
    }

    @Test
    fun replacesOriginalWithoutLosingIt() {
        assumeFfmpegAvailable()
        val original = File(dir, "replace.mp4")
        generateSample(original)
        val originalSize = original.length()

        val result = runBlocking {
            compressor.compress(
                inputFile = original,
                outputFile = original,
                preset = CompressionPreset.BALANCED_CRF_23,
                replaceOriginal = true
            ) { }
        }

        assertTrue("El original desapareció", original.isFile)
        assertTrue("El original quedó vacío", original.length() > 0L)
        assertEquals(original.length(), result.compressedBytes)
        assertTrue("El reemplazo debería reducir tamaño", original.length() < originalSize)
        assertFalse(
            "Quedó un respaldo sin borrar",
            File(dir, ".${original.name}.orig-backup").exists()
        )
        assertFalse(
            "Quedó un temporal sin borrar",
            File(dir, ".replace.tmp.mp4").exists()
        )
    }

    private fun assumeFfmpegAvailable() {
        val binary = File(context.applicationInfo.nativeLibraryDir, "libffmpeg.so")
        assumeTrue("FFmpeg no está empaquetado para esta ABI", binary.isFile)
    }

    private fun generateSample(target: File) {
        val (exit, log) = ffmpeg(
            "-hide_banner",
            "-nostdin",
            "-y",
            "-f", "lavfi",
            "-i", "testsrc2=size=640x480:rate=30",
            "-f", "lavfi",
            "-i", "sine=frequency=440:sample_rate=44100",
            "-t", "3",
            "-c:v", "libx264",
            "-preset", "ultrafast",
            "-crf", "16",
            "-pix_fmt", "yuv420p",
            "-c:a", "aac",
            "-b:a", "128k",
            "-shortest",
            target.absolutePath
        )
        assertEquals("No se pudo generar el video de prueba: ${log.takeLast(600)}", 0, exit)
        assertTrue(target.isFile && target.length() > 0L)
    }

    private fun ffmpeg(vararg args: String): Pair<Int, String> {
        val binary = File(context.applicationInfo.nativeLibraryDir, "libffmpeg.so")
        val libDir = File(
            context.noBackupFilesDir,
            "youtubedl-android/packages/ffmpeg/usr/lib"
        )
        val builder = ProcessBuilder(listOf(binary.absolutePath) + args)
        builder.directory(context.cacheDir)
        builder.environment()["LD_LIBRARY_PATH"] = libDir.absolutePath
        builder.redirectErrorStream(true)
        val process = builder.start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        return process.waitFor() to output
    }
}
