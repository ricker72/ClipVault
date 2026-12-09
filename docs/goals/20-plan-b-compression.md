# Plan B — Real, measurable video compression

Status: **DONE** (2026-12-08; see `runs/2026-12-08-goal-b.md`)
Owner: goal orchestrator (`/goal B`)
Depends on: Plan A green (`10-plan-a-compile-recovery.md`)
Blocks: D
Files touched: compression data/UI layer, FileProvider config, tests

## Goal

Turn the Plan A "runs FFmpeg" baseline into a trustworthy compression feature:

- real progress from FFmpeg, not 0→100;
- responsive cancel that kills the process;
- atomic output (no half-written file ever visible);
- audio fallback when `-c:a copy` is rejected;
- a working `replaceOriginal` that never loses the original on failure;
- working Share/Open from the result sheet through `FileProvider`;
- a compress entry point from the Downloads screen;
- JVM tests for pure logic and one instrumented test that compresses a real file on `V49HZHRWQG6LFUKF`.

No new dependency is required. All work uses the FFmpeg binary already shipped by `io.github.junkfood02.youtubedl-android:ffmpeg:0.17.2`.

## Preconditions

```powershell
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:testDebugUnitTest
```

Both must exit `0` before starting. If not, finish Plan A first.

## Task table

| Id | Owner | Files | Verification |
| -- | ----- | ----- | ------------ |
| B1 | `general` | `data/FfmpegCommandBuilder.kt`, `data/FfmpegProgress.kt` (new), `data/VideoCompressor.kt` | `:app:testDebugUnitTest` + `:app:compileDebugKotlin` |
| B2 | `general` | `data/VideoCompressor.kt`, `data/CompressionResult.kt` (optional split) | unit + compile |
| B3 | `general` | `ui/compress/VideoCompressionViewModel.kt` | compile |
| B4 | `general` | `ui/compress/CompressVideoSheet.kt`, `ui/compress/CompressionActions.kt` (new), `res/xml/file_paths.xml` | compile + manual share |
| B5 | `general` | `ui/downloads/DownloadsScreen.kt` | compile |
| B6 | `general` | `test/.../data/FfmpegProgressTest.kt`, `test/.../data/FfmpegCommandBuilderTest.kt` | `:app:testDebugUnitTest` |
| B7 | `general` | `androidTest/.../VideoCompressorDeviceTest.kt` | `:app:connectedDebugAndroidTest` |
| B8 | orchestrator | none | full B gates + manual device checklist |

B1 and B2 both edit `VideoCompressor.kt`; run them **sequentially**, same agent.

## B1 — Real progress and stderr capture

### B1.1 Command builder

Extend `FfmpegCommandBuilder.compression(...)` so progress is emitted on **stdout**:

```kotlin
fun compression(input: File, output: File, preset: CompressionPreset): List<String> = listOf(
    "-hide_banner",
    "-nostdin",
    "-y",
    "-progress", "pipe:1",
    "-nostats",
    "-i", input.absolutePath,
    "-c:v", "libx264",
    "-crf", preset.crf.toString(),
    "-preset", "medium",
    "-pix_fmt", "yuv420p",
    "-c:a", "copy",
    "-movflags", "+faststart",
    output.absolutePath
)
```

Keep a second builder used only for the audio fallback:

```kotlin
fun compressionWithAacAudio(input: File, output: File, preset: CompressionPreset): List<String> =
    compression(input, output, preset).toMutableList().apply {
        val audio = indexOf("-c:a")
        if (audio >= 0 && audio + 1 < size) {
            this[audio + 1] = "aac"
            add(audio + 2, "-b:a")
            add(audio + 3, "128k")
        }
    }
```

### B1.2 Progress parser (pure Kotlin, new file)

Create `app/src/main/java/io/github/ricker72/clipvault/data/FfmpegProgress.kt`:

```kotlin
package io.github.ricker72.clipvault.data

internal object FfmpegProgress {

    /** FFmpeg escribe `out_time_ms` en microsegundos (nombre histórico engañoso). */
    fun percent(line: String, durationMs: Long): Float? {
        if (durationMs <= 0L) return null
        val key = line.substringBefore('=').trim()
        if (key != "out_time_us" && key != "out_time_ms") return null
        val micros = line.substringAfter('=', "").trim().toLongOrNull() ?: return null
        if (micros < 0L) return null
        val totalMicros = durationMs * 1000.0
        return (micros / totalMicros * 100.0).toFloat().coerceIn(0f, 99f)
    }

    fun isEnd(line: String): Boolean = line.trim() == "progress=end"
}
```

### B1.3 Duration probe

In `VideoCompressor`, read duration before starting:

```kotlin
private fun durationMs(file: File): Long {
    if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) {
        val retriever = android.media.MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            retriever.release()
        }
    }
    return android.media.MediaMetadataRetriever().use { retriever ->
        retriever.setDataSource(file.absolutePath)
        retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull() ?: 0L
    }
}
```

> `MediaMetadataRetriever` is `AutoCloseable` only from API 29. Keep the API-24 branch with `release()`.

### B1.4 Runner

Rewrite `VideoCompressor.compress` to:

1. Compute `duration = durationMs(inputFile)`.
2. Build the command.
3. Start `ProcessBuilder` with `redirectErrorStream(false)` and `LD_LIBRARY_PATH`.
4. Drain stderr concurrently into a capped `StringBuilder` (keep the last ~32 KB) on `Dispatchers.IO`.
5. Read stdout line by line; on every changed integer percent call `onProgress(percent)`; on `progress=end` call `onProgress(100f)`.
6. `waitFor()`; join the stderr reader; if exit != 0 throw `IOException("FFmpeg ($exit): <tail>")`.
7. If `duration == 0`, still read stdout but only emit `0f` and `100f`.

Use `coroutineScope { }` inside `withContext(Dispatchers.IO)` so the stderr job is structured and cancelled with the compression.

Do **not** call `onProgress(100f)` before EOF/exit; a truncated file must never look complete.

**Verification**

```powershell
.\gradlew.bat :app:testDebugUnitTest --tests "io.github.ricker72.clipvault.data.*"
.\gradlew.bat :app:compileDebugKotlin
```

## B2 — Atomic output, audio fallback, replaceOriginal, robust cancel

**File:** `app/src/main/java/io/github/ricker72/clipvault/data/VideoCompressor.kt`

### B2.1 Atomic output

- Compress into a temp file **in the destination directory** with an `.mp4` suffix so FFmpeg picks the muxer:

```kotlin
val temp = File(outputFile.parentFile, ".${outputFile.nameWithoutExtension}.tmp.mp4")
```

- Delete a stale temp before starting.
- **Publish rule.** The publish step depends on `replaceOriginal`:
  - `replaceOriginal == false` (default): if `outputFile.exists()` delete it, then `temp.renameTo(outputFile)` (fallback: copy bytes, then delete the temp). Never touch `inputFile`.
  - `replaceOriginal == true`: see B2.3. **Do not delete `inputFile` here** — B2.3 owns that ordering.
- On any failure/cancel: delete the temp, leave `inputFile` and `outputFile` untouched.

### B2.2 Audio fallback

If the first run exits non-zero **and** the captured log matches any of
`codec not currently supported`, `Could not write header`, `Invalid argument`,
`Audio codec`, retry once with `FfmpegCommandBuilder.compressionWithAacAudio(...)` and a fresh temp file.

Record which command succeeded in the result (add `val usedAudioFallback: Boolean = false` to `CompressionResult` with a default, so existing tests keep compiling).

### B2.3 `replaceOriginal`

Add a parameter to `compress`:

```kotlin
suspend fun compress(
    inputFile: File,
    outputFile: File,
    preset: CompressionPreset,
    replaceOriginal: Boolean = false,
    onProgress: (Float) -> Unit
): CompressionResult
```

When `replaceOriginal` is true:

0. Callers pass `outputFile == inputFile` (the ViewModel overload in B3 does exactly that). The temp is therefore `.<inputName>.tmp.mp4` in the same directory, so both renames stay on one filesystem.
1. Compress to a temp in `inputFile.parentFile` (still atomic).
2. Rename the original to `.orig-backup` in the same directory.
3. Rename the temp to the original path.
4. Delete the backup only after step 3 succeeds.
5. If step 3 fails, restore the backup and throw; the original must survive.

Never delete the original before a valid compressed file exists. Because of this ordering, the B2.1 "delete then rename" branch must be skipped entirely when `replaceOriginal` is true.

### B2.4 Cancel

- `running?.destroy()` should be followed by `destroyForcibly()` if the process is still alive after ~500 ms.
- Set a `@Volatile private var cancelled = false`; `cancel()` sets it.
- After `waitFor()`, if `cancelled` is true, delete the temp and throw `CancellationException("Compresión cancelada")` rather than a generic `IOException`.
- `finally` always clears `running` and deletes the temp when the output was not published.

**Verification:** `:app:compileDebugKotlin` + `:app:testDebugUnitTest` exit `0`.

## B3 — ViewModel API for preset + replaceOriginal

**File:** `app/src/main/java/io/github/ricker72/clipvault/ui/compress/VideoCompressionViewModel.kt`

Add the overload the sheet needs:

```kotlin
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
```

Keep the existing `compress(inputFile, outputFile, preset)` overload and delegate to the 4-argument data-layer call. The Success state must expose `outputPath` (already present) pointing to the final file.

`cancelCompression()` must call `compressor.cancel()` before `job.cancel()` (Plan A already did this; keep it).

**Verification:** `:app:compileDebugKotlin` exits `0`.

## B4 — Sheet: progress, share, open, replaceOriginal

**Files**

- `app/src/main/java/io/github/ricker72/clipvault/ui/compress/CompressVideoSheet.kt`
- New: `app/src/main/java/io/github/ricker72/clipvault/ui/compress/CompressionActions.kt`
- `app/src/main/res/xml/file_paths.xml`

### B4.1 FileProvider paths

Replace `res/xml/file_paths.xml` with:

```xml
<?xml version="1.0" encoding="utf-8"?>
<paths>
    <external-path name="clipvault_downloads" path="Download/clipvault/" />
    <external-files-path name="compressed" path="Movies/compressed/" />
    <cache-path name="cache" path="." />
    <files-path name="files" path="." />
</paths>
```

This is required for compressed files in `getExternalFilesDir(...)/Movies/compressed` and for `replaceOriginal` results under `filesDir`.

### B4.2 `CompressionActions.kt`

```kotlin
package io.github.ricker72.clipvault.ui.compress

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

internal fun compressedContentUri(context: Context, path: String) =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))

internal fun shareCompressed(context: Context, path: String, chooserTitle: String) {
    val uri = compressedContentUri(context, path)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, chooserTitle))
}

internal fun openCompressed(context: Context, path: String) {
    val uri = compressedContentUri(context, path)
    val view = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "video/mp4")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(view)
}
```

If `context.startActivity` throws `ActivityNotFoundException`, catch it and show a Toast (`R.string.toast_no_app_to_open` already exists).

### B4.3 Sheet changes

- Restore the `replaceOriginal` switch and pass it to `viewModel.compress(inputFile, selectedPreset, replaceOriginal)`.
- On `Success`, replace the dead "share" button with:

```kotlin
TextButton(onClick = { shareCompressed(context, state.outputPath, context.getString(R.string.compress_action_share)) })
```

- Add an "Open" `TextButton` calling `openCompressed(context, state.outputPath)`.
- Keep Close = `viewModel.reset(); onDismiss()`.
- Progress text uses `state.progress.toInt()`; no `/100f` bug (Plan A kept `progress / 100f` for `LinearProgressIndicator`, which is correct because `progress` is 0..100).
- Cancel must call `viewModel.cancelCompression()` and dismiss.

**Verification:** `:app:assembleDebug` exits `0`. On device: compress a short video, tap Share, pick any app; tap Open, a player starts. No `FileUriExposedException`, no `IllegalArgumentException`.

## B5 — Compress from the Downloads screen

**File:** `app/src/main/java/io/github/ricker72/clipvault/ui/downloads/DownloadsScreen.kt`

1. Add state:

```kotlin
var compressRecord by remember { mutableStateOf<DownloadRecord?>(null) }
val compressionViewModel = remember { VideoCompressionViewModel(context) }
```

2. Pass `onCompress = { record -> compressRecord = record }` to `DownloadsContent`.
3. Render the sheet above/below the list when a record is selected:

```kotlin
compressRecord?.let { record ->
    val input = remember(record) { localVideoFile(context, record) }
    if (input != null) {
        CompressVideoSheet(
            viewModel = compressionViewModel,
            inputFile = input,
            onDismiss = {
                compressionViewModel.reset()
                compressRecord = null
            }
        )
    }
}
```

4. Add the local-file helper in the same file (private):

```kotlin
private fun localVideoFile(context: Context, record: DownloadRecord): File? {
    val raw = record.lastSnapshot?.localUri ?: return null
    val name = record.lastSnapshot?.fileName ?: record.label
    val extension = name.substringAfterLast('.', "mp4").take(5).ifBlank { "mp4" }
    if (raw.startsWith("content://")) {
        val dir = File(context.cacheDir, "compress_input").apply { mkdirs() }
        val out = File(dir, record.id.replace(':', '_') + "." + extension)
        return runCatching {
            context.contentResolver.openInputStream(Uri.parse(raw))!!.use { input ->
                out.outputStream().use { output -> input.copyTo(output) }
            }
            out.takeIf { it.length() > 0L }
        }.getOrNull()
    }
    val path = Uri.parse(raw).path ?: raw
    return File(path).takeIf { it.isFile }
}
```

5. Only VIDEO records show the compress action already (`DownloadItemCard` checks `preview.format == VIDEO`); do not change that.

**Verification:** `:app:assembleDebug`, then on device: Downloads → finished video → Compress → sheet opens with presets → compress → progress moves → success.

## B6 — JVM tests (no device)

**File 1:** `app/src/test/java/io/github/ricker72/clipvault/data/FfmpegProgressTest.kt`

Cases:

| Input | Duration | Expected |
| ----- | -------- | -------- |
| `out_time_us=5000000` | `10_000` | `50f` |
| `out_time_ms=2500000` | `10_000` | `25f` |
| `out_time_us=20000000` | `10_000` | `99f` (clamped) |
| `progress=end` via `isEnd` | any | `true` |
| `speed=8x` | any | `null` |
| `out_time_us=abc` | any | `null` |
| `out_time_us=1000` | `0` | `null` |

**File 2:** `app/src/test/java/io/github/ricker72/clipvault/data/FfmpegCommandBuilderTest.kt`

Assertions:

- output path is the last argument;
- `-c:v libx264`, `-pix_fmt yuv420p`, `-movflags +faststart` present;
- `-crf` equals each preset's `crf`;
- `-progress pipe:1` and `-nostats` present;
- `compressionWithAacAudio` contains `-c:a aac -b:a 128k` and no `-c:a copy`;
- `-hide_banner`, `-nostdin`, `-y` precede `-i`.

Keep the existing `VideoCompressorTest` passing. Add a `savedPercentage` boundary test: `original=0` must not divide by zero (if the code computes it, cover it here or in an existing result calculator).

**Verification**

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

## B7 — Instrumented test on the real device

**File:** `app/src/androidTest/java/io/github/ricker72/clipvault/VideoCompressorDeviceTest.kt`

Requirements:

- `@RunWith(AndroidJUnit4::class)`.
- `@Before` initializes `YoutubeDL.getInstance().init(context)` and `FFmpeg.getInstance().init(context)`.
- Generate a 2-second sample with FFmpeg `lavfi`; assert exit `0`.
- Compress it with `VideoCompressor(context).compress(...)`, collecting progress.
- Assert: output exists, length > 0, `savedPercentage > 0`, at least one progress value strictly between `0f` and `100f` (or `100f` at the end), and `usedAudioFallback == false` for the generated libx264 sample.
- A second test compresses to a temp and calls the `replaceOriginal` path, asserting the original path still exists and is the compressed file.
- Always delete the test directory in `@After`.
- Skip with `Assume.assumeTrue` if the device has no `arm64-v8a`/executable FFmpeg (it does, per `DEPENDENCIES.md` §5, so this is a guard only).

**Verification**

```powershell
.\gradlew.bat :app:assembleDebugAndroidTest
.\gradlew.bat :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=io.github.ricker72.clipvault.VideoCompressorDeviceTest
```

Expected: both tests PASS on `V49HZHRWQG6LFUKF`.

## B8 — Gates and manual acceptance

```powershell
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleDebugAndroidTest
.\gradlew.bat :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=io.github.ricker72.clipvault.VideoCompressorDeviceTest
```

Manual checklist on the device (screenshots optional, logcat required):

1. Compress a 10–30 s video from Downloads.
2. Progress advances through several integer values; it does not jump 0 → 100.
3. Cancel mid-run: process stops (`adb shell ps -A | Select-String ffmpeg` shows nothing), no file in `Movies/compressed`.
4. Complete: output plays with audio.
5. Share opens the system chooser; the target app can read the file.
6. Open starts a video player.
7. `replaceOriginal` keeps exactly one file at the original path and it is playable.
8. Force-stop and reopen: the app does not crash; the compressed file is still accessible.

```powershell
& $adb logcat -d -s ClipVault AndroidRuntime:E | Select-Object -Last 100
& $adb shell run-as io.github.ricker72.clipvault ls -l /data/user/0/io.github.ricker72.clipvault/files/Movies/compressed
```

## Definition of done

- [x] Progress parser and command builder covered by JVM tests.
- [x] Device test compresses a generated video and passes instrumentation.
- [x] No `FFmpeg.execute`/`kill` references remain anywhere.
- [x] `file_paths.xml` covers `Movies/compressed` and cache/files.
- [x] Manual checklist items 1–8 verified with logcat evidence.
- [x] Run log written; INDEX status updated.

## Risks

| Risk | Mitigation |
| ---- | ---------- |
| Some inputs have no audio track; `-c:a copy` is fine with none | FFmpeg ignores audio options when no audio stream exists; do not over-engineer. |
| `-c:a copy` fails on an unusual audio codec | One AAC retry is implemented; still non-zero → clean Error with the log tail. |
| Progress denominator wrong (VFR, missing metadata) | `durationMs == 0` falls back to 0/100; never fake intermediate values. |
| `renameTo` across filesystems fails | Temp lives in the destination directory; fallback copy+delete is specified. |
| Cancelling a blocking `readText` | Plan B reads stderr on a separate coroutine and kills the process; the stream closes on destroy. |
| `FileProvider` requires `<external-files-path>` | Added in B4.1; verify with the device checklist. |

## Out of scope

- Background/automatic compression after download (the preference exists but is not wired; see Plan C decision C6).
- `Media3`/`Transformer`; keep FFmpeg.
- Changing the preset enum or public data contracts beyond additive defaults.
