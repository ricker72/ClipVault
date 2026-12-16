package io.github.ricker72.clipvault.ui.downloads

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.extractSingleUrl
import io.github.ricker72.clipvault.data.detectPlatform
import io.github.ricker72.clipvault.data.Platform
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class ClipVaultDownloadViewModel(private val context: Context) : ViewModel() {

    private var downloadJob: Job? = null
    private var processId: String = ""

    private val _downloadState = MutableStateFlow<DownloadUiState>(DownloadUiState.Idle)
    val downloadState: StateFlow<DownloadUiState> = _downloadState.asStateFlow()

    fun startDownload(url: String, outputDir: File) {
        cancelDownload()
        val normalized = extractSingleUrl(url.trim())
        if (normalized == null) {
            _downloadState.value = DownloadUiState.Error(context.getString(R.string.direct_download_invalid_url))
            return
        }
        val platform = detectPlatform(normalized)
        processId = "clipvault_direct_${System.currentTimeMillis()}_${UUID.randomUUID()}"
        val startedAt = System.currentTimeMillis()
        downloadJob = viewModelScope.launch {
            try {
                val request = YoutubeDLRequest(normalized).apply {
                    addOption("-o", "${outputDir.absolutePath}/%(title)s.%(ext)s")
                    addOption("-f", "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best[ext=mp4]/best")
                    addOption("--newline")
                    addOption("--no-mtime")
                    addOption("--no-check-certificates")
                    addOption("--no-warnings")
                    addOption("--no-call-home")
                    addOption("--no-check-formats")
                    if (platform == Platform.YOUTUBE) {
                        addOption("--extractor-args", "youtube:player_client=android_vr,web_safari")
                        addOption("--user-agent", "com.google.android.youtube/19.31.37 (Linux; U; Android 14) gzip")
                    }
                }
                // Run blocking yt-dlp on IO dispatcher to avoid ANR on main thread
                withContext(Dispatchers.IO) {
                    YoutubeDL.getInstance().execute(request, processId) { progress, _, line ->
                        val cleanLine = line?.trim()?.takeIf { it.isNotEmpty() }
                            ?: context.getString(R.string.direct_download_status_downloading)
                        _downloadState.update {
                            DownloadUiState.Downloading(
                                progress = progress.coerceIn(0f, 100f),
                                statusLine = cleanLine
                            )
                        }
                    }
                }
                val produced = producedFiles(outputDir, startedAt)
                _downloadState.value = DownloadUiState.Completed(outputDir.absolutePath, produced)
            } catch (e: CancellationException) {
                _downloadState.value = DownloadUiState.Idle
                throw e
            } catch (e: Exception) {
                _downloadState.value = DownloadUiState.Error(e.message
                    ?: context.getString(R.string.direct_download_unknown_error))
            }
        }
    }

    fun cancelDownload() {
        val id = processId
        if (id.isNotBlank()) {
            runCatching { YoutubeDL.getInstance().destroyProcessById(id) }
        }
        downloadJob?.cancel()
        downloadJob = null
        _downloadState.value = DownloadUiState.Idle
    }

    fun resetState() {
        _downloadState.value = DownloadUiState.Idle
    }
}
