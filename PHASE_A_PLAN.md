# Phase A Plan: Add Subtitle Support (.srt/.vtt) to VideoPlayerScreen

## Files to Create

### 1. `app/build.gradle.kts` (modify) — Add ExoPlayer dependencies
```kotlin
// Add to dependencies block
val exoPlayerVersion = "1.5.1"
implementation("androidx.media3:media3-exoplayer:$exoPlayerVersion")
implementation("androidx.media3:media3-ui:$exoPlayerVersion")
implementation("androidx.media3:media3-common:$exoPlayerVersion")
```

### 2. `data/MediaScanner.kt` (new) — Scan vault for video files with sidecar subtitles
```kotlin
package io.github.ricker72.clipvault.data

import java.io.File

internal data class MediaFile(
    val videoFile: File,
    val subtitleFile: File?,
    val itemId: String
)

internal object MediaScanner {
    fun scanVault(vaultDir: File): List<MediaFile>
    private fun findSubtitleFor(videoFile: File): File?
    private fun isVideoFile(file: File): Boolean
    private fun isSubtitleFile(file: File): Boolean
}
```

### 3. `data/SubtitleParser.kt` (new) — Parse .srt and .vtt files
```kotlin
package io.github.ricker72.clipvault.data

import java.io.File

internal data class SubtitleCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

internal data class SubtitleTrack(
    val cues: List<SubtitleCue>
)

internal object SubtitleParser {
    fun parse(file: File): Result<SubtitleTrack>
    private fun parseSrt(content: String): Result<List<SubtitleCue>>
    private fun parseVtt(content: String): Result<List<SubtitleCue>>
    private fun parseTimecodeSrt(timecode: String): Long
    private fun parseTimecodeVtt(timecode: String): Long
}
```

### 4. `ui/player/SubtitleOverlay.kt` (new) — Compose overlay for timed subtitle text
```kotlin
package io.github.ricker72.clipvault.ui.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.ricker72.clipvault.data.SubtitleTrack

@Composable
internal fun SubtitleOverlay(
    modifier: Modifier = Modifier,
    subtitleTrack: SubtitleTrack?,
    currentPositionMs: Long,
    onSubtitleChange: (String?) -> Unit = {}
)

@Composable
internal fun CurrentSubtitleText(
    subtitleTrack: SubtitleTrack?,
    currentPositionMs: Long
): String?
```

### 5. `ui/player/VideoPlayerScreen.kt` (new) — Full-screen ExoPlayer screen with subtitle overlay
```kotlin
package io.github.ricker72.clipvault.ui.player

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import io.github.ricker72.clipvault.data.MediaFile

internal class VideoPlayerViewModel(
    private val mediaFile: MediaFile
) : ViewModel() {
    val mediaFile: MediaFile
    val subtitleTrack: StateFlow<SubtitleTrack?>
    fun onPositionUpdate(positionMs: Long)
    fun onReady()
    fun onRelease()
}

@Composable
internal fun VideoPlayerScreen(
    viewModel: VideoPlayerViewModel,
    onClose: () -> Unit
)
```

### 6. `MainActivity.kt` (modify) — Add VideoPlayer to Screen sealed class and AppNavigation
```kotlin
// In Screen sealed interface:
@Parcelize
data class VideoPlayer(
    val mediaFile: MediaFile,
    val returnScreen: Screen
) : Screen

// In AppNavigation when clause:
is Screen.VideoPlayer -> VideoPlayerScreen(...)
```

### 7. `DownloadActions.kt` (modify) — Replace openDownloadedFile to navigate to VideoPlayerScreen
```kotlin
// Change openDownloadedFile to return Screen.VideoPlayer or navigate directly
// Requires access to navigation controller - may need to restructure
```

### 8. `SubtitleParserTest.kt` (new) — Unit tests for SRT/VTT parsing
```kotlin
// Test cases: .srt with 3 cues, .vtt with 2 cues, malformed files, empty files
```

## Files to Modify

### 9. `app/build.gradle.kts` — Add ExoPlayer dependencies
### 10. `MainActivity.kt` — Add VideoPlayer Screen, handle navigation
### 11. `ui/downloads/DownloadActions.kt` — Replace openDownloadedFile with navigation to VideoPlayerScreen
### 12. `ui/library/MediaLibraryScreen.kt` — Update onOpen to navigate to VideoPlayerScreen

## Function Signatures Summary

```kotlin
// MediaScanner.kt
fun scanVault(vaultDir: File): List<MediaFile>
fun findSubtitleFor(videoFile: File): File?

// SubtitleParser.kt
fun parse(file: File): Result<SubtitleTrack>
fun parseSrt(content: String): Result<List<SubtitleCue>>
fun parseVtt(content: String): Result<List<SubtitleCue>>

// SubtitleOverlay.kt
@Composable
fun SubtitleOverlay(
    modifier: Modifier,
    subtitleTrack: SubtitleTrack?,
    currentPositionMs: Long,
    onSubtitleChange: (String?) -> Unit
)

// VideoPlayerScreen.kt
class VideoPlayerViewModel(mediaFile: MediaFile) : ViewModel()
@Composable
fun VideoPlayerScreen(viewModel: VideoPlayerViewModel, onClose: () -> Unit)

// Navigation
Screen.VideoPlayer(mediaFile: MediaFile, returnScreen: Screen)
```

## Constraints Checklist
- [x] No new subtitle library — manual SRT/VTT parsing
- [x] No ExoPlayer track selection modification — manual Compose overlay
- [x] Sidecar files not shown in MediaLibraryScreen
- [x] UTF-8 only for subtitle files
- [x] No AndroidManifest.xml changes
- [x] No ExoPlayerManager.kt (will use ExoPlayer directly in ViewModel)

## Verification Steps
1. Compile: `./gradlew :app:assembleDebug`
2. Unit tests: `./gradlew :app:test --tests "*SubtitleParserTest*"`
3. Device test matrix:
   - Download video, add .srt with same basename → play → verify subtitles appear at correct timestamps
   - Download video, add .vtt with same basename → play → verify subtitles appear
   - Video without subtitle → play → no overlay shown
   - Seek forward/backward → subtitles update correctly
   - Pause/resume → subtitles sync correctly