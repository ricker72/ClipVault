package io.github.ricker72.clipvault.ui.compress

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.ricker72.clipvault.data.CompressionPreset
import io.github.ricker72.clipvault.data.VideoCompressor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/** Estado reactivo del flujo de compresión de video. */
sealed class CompressionUiState {
    object Idle : CompressionUiState()
    data class Compressing(val progress: Float, val fileName: String) : CompressionUiState()
    data class Success(
        val outputPath: String,
        val originalSizeMb: Double,
        val newSizeMb: Double,
        val savedPercent: Int
    ) : CompressionUiState()
    data class Error(val message: String) : CompressionUiState()
}

/** ViewModel de compresión de video. Expone [uiState] para observar en Compose. */
class VideoCompressionViewModel(private val context: Context) : ViewModel() {

    private val compressor = VideoCompressor(context)
    private var compressionJob: Job? = null

    private val _uiState = MutableStateFlow<CompressionUiState>(CompressionUiState.Idle)
    val uiState: StateFlow<CompressionUiState> = _uiState.asStateFlow()

    /**
     * Comprime [inputFile] a [outputFile] usando [preset].
     *
     * El callback [onProgress] recibe el porcentaje de progreso (0f a 100f).
     */
    fun compress(
        inputFile: File,
        outputFile: File,
        preset: CompressionPreset,
        replaceOriginal: Boolean = false
    ) {
        cancelCompression()

        compressionJob = viewModelScope.launch {
            try {
                _uiState.value = CompressionUiState.Compressing(0f, inputFile.name)

                val result = compressor.compress(
                    inputFile = inputFile,
                    outputFile = outputFile,
                    preset = preset,
                    replaceOriginal = replaceOriginal
                ) { progress ->
                    _uiState.value = CompressionUiState.Compressing(progress, inputFile.name)
                }

                val originalMb = result.originalBytes / (1024.0 * 1024.0)
                val newMb = result.compressedBytes / (1024.0 * 1024.0)
                _uiState.value = CompressionUiState.Success(
                    outputPath = outputFile.absolutePath,
                    originalSizeMb = originalMb,
                    newSizeMb = newMb,
                    savedPercent = result.savedPercentage
                )
            } catch (e: CancellationException) {
                _uiState.value = CompressionUiState.Idle
                throw e
            } catch (e: Exception) {
                // Si el Job fue cancelado, no publiques un error engañoso.
                if (!isActive) return@launch
                _uiState.value = CompressionUiState.Error(e.message ?: "Error al comprimir")
            }
        }
    }

    /**
     * Comprime [inputFile] calculando el destino.
     *
     * Con [replaceOriginal] = true el resultado sustituye al propio archivo de
     * entrada; en caso contrario se escribe en `Movies/compressed`.
     */
    fun compress(
        inputFile: File,
        preset: CompressionPreset,
        replaceOriginal: Boolean = false
    ) {
        val root = context.getExternalFilesDir(android.os.Environment.DIRECTORY_MOVIES)
            ?: context.filesDir
        val dir = File(root, "compressed").apply { mkdirs() }
        val output = if (replaceOriginal) {
            inputFile
        } else {
            File(dir, inputFile.nameWithoutExtension + "_compressed.mp4")
        }
        compress(inputFile, output, preset, replaceOriginal)
    }

    /** Cancela la compresión en curso y destruye el proceso FFmpeg. */
    fun cancelCompression() {
        compressor.cancel()
        compressionJob?.cancel()
        compressionJob = null
        _uiState.value = CompressionUiState.Idle
    }

    /** Reinicia el estado a Idle. */
    fun reset() {
        cancelCompression()
    }

    override fun onCleared() {
        compressor.cancel()
        super.onCleared()
    }
}
