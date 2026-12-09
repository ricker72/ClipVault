package io.github.ricker72.clipvault.ui.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class ClipVaultDownloadViewModel : ViewModel() {

    private var downloadJob: Job? = null
    private var processId: String = ""

    private val _downloadState = MutableStateFlow<DownloadUiState>(DownloadUiState.Idle)
    val downloadState: StateFlow<DownloadUiState> = _downloadState.asStateFlow()

    fun startDownload(url: String, outputDir: File) {
        cancelDownload()
        processId = "clipvault_${System.currentTimeMillis()}"
        val startedAt = System.currentTimeMillis()
        downloadJob = viewModelScope.launch {
            try {
                val request = YoutubeDLRequest(url).apply {
                    addOption("-o", "${outputDir.absolutePath}/%(title)s.%(ext)s")
                    addOption("-f", "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best[ext=mp4]/best")
                    addOption("--newline")
                    addOption("--no-mtime")
                }
                YoutubeDL.getInstance().execute(request, processId) { progress, _, line ->
                    val cleanLine = line?.trim()?.takeIf { it.isNotEmpty() } ?: "Descargando…"
                    _downloadState.update {
                        DownloadUiState.Downloading(
                            progress = progress.coerceIn(0f, 100f),
                            statusLine = cleanLine
                        )
                    }
                }
                val produced = producedFiles(outputDir, startedAt)
                _downloadState.value = DownloadUiState.Completed(outputDir.absolutePath, produced)
            } catch (e: CancellationException) {
                _downloadState.value = DownloadUiState.Idle
                throw e
            } catch (e: Exception) {
                _downloadState.value = DownloadUiState.Error(e.message ?: "Error desconocido")
            }
        }
    }

    private fun producedFiles(dir: File, since: Long): List<File> =
        dir.listFiles()?.filter { it.isFile && it.lastModified() >= since }.orEmpty()

    fun cancelDownload() {
        YoutubeDL.getInstance().destroyProcessById(processId)
        downloadJob?.cancel()
        downloadJob = null
        _downloadState.value = DownloadUiState.Idle
    }

    fun resetState() {
        _downloadState.value = DownloadUiState.Idle
    }
}
