package io.github.ricker72.clipvault.ui.downloads

/** Estado reactivo de una descarga de ClipVault. */
sealed interface DownloadUiState {
    data object Idle : DownloadUiState
    data class Downloading(
        val progress: Float = 0f,
        val statusLine: String = "Preparando descarga…"
    ) : DownloadUiState
    data class Completed(val outputDirPath: String) : DownloadUiState
    data class Error(val message: String) : DownloadUiState
}
