package io.github.ricker72.clipvault.ui.downloads

import java.io.File

/** Estado reactivo de una descarga de ClipVault. */
sealed interface DownloadUiState {
    data object Idle : DownloadUiState
    data class Downloading(
        val progress: Float = 0f,
        val statusLine: String = "Preparando descarga…"
    ) : DownloadUiState
    data class Completed(
        val outputDirPath: String,
        val files: List<File> = emptyList()
    ) : DownloadUiState
    data class Error(val message: String) : DownloadUiState
}
