package io.github.ricker72.clipvault.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.ricker72.clipvault.Screen
import io.github.ricker72.clipvault.data.MediaFile
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text

@Composable
internal fun VideoPlayerScreen(
    mediaFile: MediaFile,
    returnScreen: Screen
) {
    val viewModel = remember { VideoPlayerViewModel(mediaFile) }
    Text(
        text = "Reproductor en construcción",
        style = MaterialTheme.typography.bodyLarge
    )
}

internal class VideoPlayerViewModel(
    val mediaFile: MediaFile
)