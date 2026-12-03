package io.github.ricker72.clipvault.media

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import androidx.annotation.StringRes
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.localizedException
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer

/**
 * Une una pista de vídeo y otra de audio en un único MP4 sin recodificar.
 *
 * Copia las muestras tal cual llegan del CDN: es rápido, no pierde calidad y no
 * depende de códecs externos. Sólo se usa con MP4/AVC + MP4/AAC, que es lo que
 * entrega el reproductor con el perfil de Android.
 */
internal object DashMuxer {

    fun mux(videoFile: File, audioFile: File, outputFile: File): Result<Long> = runCatching {
        requireFile(videoFile, "vídeo")
        requireFile(audioFile, "audio")
        outputFile.parentFile?.let { parent ->
            if (!parent.exists() && !parent.mkdirs()) {
                throw localizedException(R.string.error_create_output_directory)
            }
        }

        val videoExtractor = MediaExtractor()
        val audioExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        try {
            videoExtractor.setDataSource(videoFile.absolutePath)
            audioExtractor.setDataSource(audioFile.absolutePath)

            val videoIndex = firstTrackIndex(videoExtractor, "video/")
            val audioIndex = firstTrackIndex(audioExtractor, "audio/")
            val videoFormat = videoExtractor.getTrackFormat(videoIndex)
            val audioFormat = audioExtractor.getTrackFormat(audioIndex)

            videoExtractor.selectTrack(videoIndex)
            audioExtractor.selectTrack(audioIndex)

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val videoTrack = muxer.addTrack(videoFormat)
            val audioTrack = muxer.addTrack(audioFormat)
            muxer.start()

            copySamples(videoExtractor, muxer, videoTrack, bufferSize(videoFormat, audioFormat))
            copySamples(audioExtractor, muxer, audioTrack, bufferSize(videoFormat, audioFormat))
            muxer.stop()

            outputFile.length()
        } catch (error: Throwable) {
            outputFile.delete()
            throw error
        } finally {
            runCatching { muxer?.release() }
            runCatching { videoExtractor.release() }
            runCatching { audioExtractor.release() }
        }
    }

    private fun requireFile(file: File, label: String) {
        if (!file.isFile || file.length() <= 0L) {
            throw localizedException(R.string.error_missing_mux_file, label)
        }
    }

    private fun firstTrackIndex(extractor: MediaExtractor, prefix: String): Int {
        for (index in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(index).getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith(prefix, ignoreCase = true)) return index
        }
        throw localizedException(R.string.error_missing_mux_track, prefix.trimEnd('/'))
    }

    private fun bufferSize(videoFormat: MediaFormat, audioFormat: MediaFormat): Int {
        val declared = maxOf(
            videoFormat.intOrZero(MediaFormat.KEY_MAX_INPUT_SIZE),
            audioFormat.intOrZero(MediaFormat.KEY_MAX_INPUT_SIZE)
        )
        return maxOf(declared, MIN_BUFFER_BYTES)
    }

    private fun MediaFormat.intOrZero(key: String): Int =
        if (containsKey(key)) runCatching { getInteger(key) }.getOrDefault(0) else 0

    private fun copySamples(
        extractor: MediaExtractor,
        muxer: MediaMuxer,
        trackIndex: Int,
        bufferSize: Int
    ) {
        val buffer = ByteBuffer.allocateDirect(bufferSize)
        val info = MediaCodec.BufferInfo()
        while (true) {
            val size = extractor.readSampleData(buffer, 0)
            if (size < 0) break
            val sampleFlags = if (
                extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0
            ) {
                MediaCodec.BUFFER_FLAG_KEY_FRAME
            } else {
                0
            }
            info.set(0, size, extractor.sampleTime, sampleFlags)
            buffer.position(0)
            buffer.limit(size)
            muxer.writeSampleData(trackIndex, buffer, info)
            extractor.advance()
        }
    }

    private const val MIN_BUFFER_BYTES = 2 * 1024 * 1024
}
