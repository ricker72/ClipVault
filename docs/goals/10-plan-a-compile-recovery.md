# Plan A — Compile recovery and first launch (hard prerequisite)

Status: **DONE** (2026-12-08) — see `docs/goals/runs/2026-12-08-goal-a.md`
Owner: goal orchestrator (`/goal A`)
Depends on: none
Blocks: B, C, D
Evidence baseline: `00-diagnosis.md` (93 errors, 5 files)

## Goal

Make `:app:compileDebugKotlin` exit `0`, install the APK on `V49HZHRWQG6LFUKF`, and open the app without a crash. Compression must invoke the **real** FFmpeg binary (no fake stub), but progress, cancel semantics, atomic replace and sharing are Plan B.

At the end of Plan A:

- `AppTab.LIBRARY` renders a real media-library screen backed by `DownloadRegistry`.
- `CompressVideoSheet` compiles and calls the real 3-argument ViewModel API.
- `VideoCompressor` runs `nativeLibraryDir/libffmpeg.so` with `LD_LIBRARY_PATH` set.
- No production file is deleted to make the build pass.

## Preconditions

Run the preflight in `DEPENDENCIES.md` §6. Then confirm the baseline is still 93 errors:

```powershell
.\gradlew.bat :app:compileDebugKotlin 2>&1 | Tee-Object -FilePath compile-a-baseline.log
```

If the error count or file list differs from `00-diagnosis.md`, stop and re-run `diagnose` first.

**Device availability (checked 2026-12-08):** `adb devices` currently returns **no connected device**. The compile/test parts of Plan A can run without it, but the install/launch gate cannot. If the device is still absent when you reach the device gate, mark it `BLOCKED (no device)`, complete the host-only gates, and stop before claiming A is done.

```powershell
$adb = "C:\Users\samatha\AppData\Local\Android\Sdk\platform-tools\adb.exe"
& $adb devices
```

Expected before the device gate: exactly one line `<serial>\tdevice`, with serial `V49HZHRWQG6LFUKF`. If it is empty or `offline`, reconnect USB, unlock the phone, accept the RSA prompt, then `& $adb kill-server; & $adb start-server`.

## Task table

| Id | Owner | Files | Verification |
| -- | ----- | ----- | ------------ |
| A0 | orchestrator | `.gitignore`, git branch | `git status --short` shows no analysis logs |
| A1 | `general` | `data/FfmpegCommandBuilder.kt` (new), `data/VideoCompressor.kt`, `ui/compress/VideoCompressionViewModel.kt` | `:app:compileDebugKotlin` + `:app:testDebugUnitTest` |
| A2 | `general` | `ui/compress/CompressVideoSheet.kt` | `:app:compileDebugKotlin` |
| A3 | `general` | `ui/library/MediaLibraryViewModel.kt` | `:app:compileDebugKotlin` |
| A7 | `general` | `res/values/strings.xml`, `res/values-es/strings.xml`, `app/build.gradle.kts` | `:app:assembleDebug` (resource link) |
| A4 | `general` | `ui/library/MediaLibraryScreen.kt` (full rewrite) | `:app:compileDebugKotlin` |
| A5 | `general` | `MainActivity.kt` | `:app:compileDebugKotlin` |
| A6 | `general` | `ui/components/AppBottomBar.kt` | `:app:compileDebugKotlin` |
| A8 | orchestrator | none | A-gates + device install/launch |

Never let two agents edit the same file. A1/A2 touch different files and may run in parallel; A4/A5/A6 must run **after** A7 because they reference the new strings.

## A0 — Safety snapshot (orchestrator only)

The working tree contains uncommitted WIP. Before editing:

1. Append these lines to `.gitignore`:

```gitignore
compile2.log
compile_out.txt
errs_clean.txt
compile-a-baseline.log
*.log
```

2. Create a snapshot branch and commit the WIP with the mandatory trailer:

```powershell
git checkout -b wip/pre-goal-a
git add -A
git commit -m "wip: snapshot before goal A`n`nCo-authored-by: Big Pickle <big-pickle@users.noreply.github.com>"
git checkout main
```

> If the user refuses new commits, copy `app/src/main` to `%TEMP%\clipvault-pre-goal-a\` and record the path in the run log instead. Do not proceed without a rollback point.

Rollback for any task:

```powershell
git diff -- <file>          # inspect
git checkout -- <file>      # only for files changed by this plan
```

Do **not** run `git clean` or `git checkout .`.

## A1 — Real FFmpeg process runner

**Files**

- New: `app/src/main/java/io/github/ricker72/clipvault/data/FfmpegCommandBuilder.kt`
- Rewrite: `app/src/main/java/io/github/ricker72/clipvault/data/VideoCompressor.kt`
- Edit: `app/src/main/java/io/github/ricker72/clipvault/ui/compress/VideoCompressionViewModel.kt`

**A1.1** Create the pure command builder (no Android types, so JVM tests can use it):

```kotlin
package io.github.ricker72.clipvault.data

import java.io.File

/** Construye argumentos de FFmpeg; puro para poder probarlo en la JVM. */
internal object FfmpegCommandBuilder {
    fun compression(input: File, output: File, preset: CompressionPreset): List<String> = listOf(
        "-hide_banner",
        "-nostdin",
        "-y",
        "-i", input.absolutePath,
        "-c:v", "libx264",
        "-crf", preset.crf.toString(),
        "-preset", "medium",
        "-pix_fmt", "yuv420p",
        "-c:a", "copy",
        "-movflags", "+faststart",
        output.absolutePath
    )
}
```

**A1.2** Replace `VideoCompressor.kt` with a real process runner. Requirements:

- Binary: `File(context.applicationInfo.nativeLibraryDir, "libffmpeg.so")`.
- Ensure the unpacked libraries exist; if the directory is missing, call `com.yausername.ffmpeg.FFmpeg.getInstance().init(context)` once, then re-check.
- Library directory: `File(context.noBackupFilesDir, "youtubedl-android/packages/ffmpeg/usr/lib")`.
- `ProcessBuilder(listOf(binary.absolutePath) + FfmpegCommandBuilder.compression(...))`.
- `builder.environment()["LD_LIBRARY_PATH"] = libDir.absolutePath`.
- `builder.redirectErrorStream(true)` and drain the merged stream **while the process runs** (`bufferedReader().use { it.readText() }` before `waitFor()`), which cannot deadlock.
- If the exit code is non-zero or the output is missing/empty, throw `IOException` containing the last ~600 chars of FFmpeg output.
- Keep `@Volatile private var running: Process?` and `fun cancel() { running?.destroy() }`.
- `onProgress(0f)` before start, `onProgress(100f)` after a valid output. Plan B replaces this with real progress.
- `finally` destroys a still-alive process and clears `running`.

Do not add `-c:a aac` yet (Plan B), do not write to a temp file yet (Plan B), and do not keep any `FFmpeg.execute`/`kill` call.

**A1.3** In `VideoCompressionViewModel`:

- Add `private val compressor = VideoCompressor(context)`.
- Use `compressor.compress(...)` instead of constructing a new instance inside the coroutine.
- `cancelCompression()` must call `compressor.cancel()` **before** cancelling the job.
- In the generic `catch (e: Exception)` block, skip publishing `Error` when `!isActive` (the job was cancelled).
- Override `onCleared()` and call `compressor.cancel()`.

**Verification**

```powershell
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:testDebugUnitTest --tests "io.github.ricker72.clipvault.data.*"
```

Expected: `BUILD SUCCESSFUL` **or** only errors from files owned by A2–A6. Use `errs_clean.txt` style filtering to prove that `VideoCompressor.kt` and `VideoCompressionViewModel.kt` no longer appear in the error list.

## A2 — Fix `CompressVideoSheet.kt`

**File:** `app/src/main/java/io/github/ricker72/clipvault/ui/compress/CompressVideoSheet.kt`

1. Delete the unused import `androidx.compose.animation.animateFloatAsState` (line 4).
2. Delete `import io.github.ricker72.clipvault.data.CompressionUiState` (line 40); `CompressionUiState` lives in this package.
3. Add `import androidx.compose.ui.platform.LocalContext` and `import android.os.Environment`.
4. In `CompressVideoSheet`, compute the output once:

```kotlin
val context = LocalContext.current
val outputFile = remember(inputFile) {
    val root = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
    val dir = File(root, "compressed").apply { mkdirs() }
    File(dir, inputFile.nameWithoutExtension + "_compressed.mp4")
}
```

5. Change the call to the existing 3-argument API:

```kotlin
viewModel.compress(inputFile, outputFile, selectedPreset)
```

6. Remove the misleading `replaceOriginal` control from `CompressSheetContent` (the `Switch` block and the `replaceOriginal`/`onReplaceChanged` parameters). Plan B restores it with a real implementation. Update the call site accordingly.

7. Leave the success-sheet "share" button as `onDismiss` for now; Plan B wires `FileProvider`.

**Verification:** `.\gradlew.bat :app:compileDebugKotlin` — `CompressVideoSheet.kt` must disappear from the error list.

## A3 — Fix `MediaLibraryViewModel.kt`

**File:** `app/src/main/java/io/github/ricker72/clipvault/ui/library/MediaLibraryViewModel.kt`

1. Add `import kotlinx.coroutines.flow.update`.
2. Change `data class MediaLibraryUiState` to `internal data class MediaLibraryUiState`.
3. Change `class MediaLibraryViewModel` to `internal class MediaLibraryViewModel`.
4. Stop classifying with a remote URL. In `groupRecords`, use the local file name and the format hint:

```kotlin
val category = classifyMediaRecord(
    mimeType = null,
    filePath = record.lastSnapshot?.fileName,
    mediaTypeHint = record.preview.format
)
```

5. `shareRecord` must not return a remote URL. For Plan A, return the local URI or null:

```kotlin
fun shareRecord(record: DownloadRecord): String? =
    record.lastSnapshot?.localUri
```

6. Remove the unused `DownloadMedia` import if it becomes unused (warning only, but keep the file tidy).

**Verification:** `.\gradlew.bat :app:compileDebugKotlin` — no error in `MediaLibraryViewModel.kt`.

## A7 — Strings and explicit Compose Foundation dependency

**Files**

- `app/src/main/res/values/strings.xml`
- `app/src/main/res/values-es/strings.xml`
- `app/build.gradle.kts`

Add these keys. Default `values/strings.xml` is English for the first block and Spanish for the rest; use English here:

```xml
<string name="tab_library">Library</string>
<string name="library_title">Media library</string>
<string name="library_subtitle">Your downloaded videos, images and audio</string>
<string name="library_search_hint">Search your library</string>
<string name="library_empty">Nothing here yet. Download something from Home.</string>
<string name="library_empty_search">No results for this search.</string>
<string name="library_category_videos">Videos</string>
<string name="library_category_images">Images</string>
<string name="library_category_audio">Audio</string>
<string name="library_action_open">Open</string>
<string name="library_action_delete">Remove from list</string>
<string name="library_unknown_title">Untitled</string>
```

Add the Spanish equivalents to `values-es/strings.xml` (`Biblioteca`, `Biblioteca multimedia`, `Buscar en tu biblioteca`, ...). `values-pt` and `values-ru` may fall back to default; do not block on them.

In `app/build.gradle.kts`, add foundation explicitly because the library screen uses `LazyColumn`/`items` and must not rely on a transitive dependency:

```kotlin
implementation("androidx.compose.foundation:foundation")
```

Place it next to the other Compose dependencies (BOM-managed, no version).

**Verification:** `.\gradlew.bat :app:assembleDebug` reaches resource merging; the new IDs resolve.

## A4 — Rewrite `MediaLibraryScreen.kt`

**File:** `app/src/main/java/io/github/ricker72/clipvault/ui/library/MediaLibraryScreen.kt`

Delete the copied compression-sheet body and replace the file with a real library screen. It must:

- Be `internal fun MediaLibraryScreen(viewModel: MediaLibraryViewModel, modifier: Modifier = Modifier)`.
- Call `DownloadRegistry.ensureLoaded(context)` in a `LaunchedEffect(Unit)` (the ViewModel only collects).
- Observe `viewModel.uiState` with `collectAsStateWithLifecycle`.
- Show a title, a search `OutlinedTextField` bound to `uiState.searchQuery` / `viewModel::updateSearchQuery`, and three `FilterChip`s (`MediaLibraryCategory.entries`) bound to `uiState.selectedCategory` / `viewModel::selectCategory`.
- Render `remember(uiState) { viewModel.filteredList() }` in a `LazyColumn` with `key = { it.id }`.
- Empty state uses `library_empty` / `library_empty_search`.
- Each row shows `record.preview.title ?: record.label`, a secondary line with `record.label` and `record.lastSnapshot?.fileName`, an **Open** button and a **Remove** button.
- Open calls the existing helper:

```kotlin
openDownloadedFile(
    context = context,
    source = record.source,
    localUri = record.lastSnapshot?.localUri,
    fileName = record.lastSnapshot?.fileName ?: record.label
)
```

- Remove calls `viewModel.deleteRecord(record)` (registry only; never deletes the file).
- Add test tags: `library_screen` on the root, `library_search`, `library_category_<NAME>`, `library_item`, `library_empty`.

Reference skeleton (adapt names/colour imports to the project):

```kotlin
package io.github.ricker72.clipvault.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.ricker72.clipvault.R
import io.github.ricker72.clipvault.data.DownloadRecord
import io.github.ricker72.clipvault.data.DownloadRegistry
import io.github.ricker72.clipvault.data.MediaLibraryCategory
import io.github.ricker72.clipvault.ui.downloads.openDownloadedFile
import io.github.ricker72.clipvault.ui.theme.LocalAppColors

@Composable
internal fun MediaLibraryScreen(
    viewModel: MediaLibraryViewModel,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val records = remember(uiState) { viewModel.filteredList() }

    LaunchedEffect(Unit) { DownloadRegistry.ensureLoaded(context) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .testTag("library_screen")
    ) {
        Text(
            text = stringResource(R.string.library_title),
            color = colors.textPrimary,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
        )
        Text(
            text = stringResource(R.string.library_subtitle),
            color = colors.textSecondary,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = viewModel::updateSearchQuery,
            label = { Text(stringResource(R.string.library_search_hint)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .testTag("library_search")
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        ) {
            MediaLibraryCategory.entries.forEach { category ->
                FilterChip(
                    selected = uiState.selectedCategory == category,
                    onClick = { viewModel.selectCategory(category) },
                    label = { Text(stringResource(category.labelRes())) },
                    modifier = Modifier.testTag("library_category_${category.name}")
                )
            }
        }

        if (records.isEmpty()) {
            Text(
                text = stringResource(
                    if (uiState.searchQuery.isBlank()) R.string.library_empty
                    else R.string.library_empty_search
                ),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .padding(top = 24.dp)
                    .testTag("library_empty")
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(records, key = { it.id }) { record ->
                    MediaLibraryRow(
                        record = record,
                        onOpen = {
                            openDownloadedFile(
                                context = context,
                                source = record.source,
                                localUri = record.lastSnapshot?.localUri,
                                fileName = record.lastSnapshot?.fileName ?: record.label
                            )
                        },
                        onDelete = { viewModel.deleteRecord(record) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaLibraryRow(
    record: DownloadRecord,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalAppColors.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("library_item"),
        colors = CardDefaults.cardColors(containerColor = colors.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = record.preview.title ?: record.label,
                color = colors.textPrimary,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOfNotNull(record.label, record.lastSnapshot?.fileName)
                    .distinct()
                    .joinToString(" · "),
                color = colors.textSecondary,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onOpen) {
                    Text(stringResource(R.string.library_action_open))
                }
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.library_action_delete))
                }
            }
        }
    }
}

private fun MediaLibraryCategory.labelRes(): Int = when (this) {
    MediaLibraryCategory.VIDEOS -> R.string.library_category_videos
    MediaLibraryCategory.IMAGES -> R.string.library_category_images
    MediaLibraryCategory.AUDIO -> R.string.library_category_audio
}
```

If `LocalAppColors` lacks a member used above, use `MaterialTheme.colorScheme` instead; do not invent colour fields.

**Verification:** `.\gradlew.bat :app:compileDebugKotlin` — zero errors in `MediaLibraryScreen.kt`.

## A5 — Repair `MainActivity.kt`

**File:** `app/src/main/java/io/github/ricker72/clipvault/MainActivity.kt`

1. Inside `when (tab)` (lines 292–334), **delete** the stray block:

```kotlin
val downloadViewModel = remember { ClipVaultDownloadViewModel() }
ClipVaultDownloadSection(
    viewModel = downloadViewModel,
    outputDir = File(context.cacheDir, "clipvault_downloads")
)
```

It is not a branch. `ClipVaultDownloadSection` is routed in Plan C.

2. Replace the broken `LIBRARY` branch with the real API:

```kotlin
AppTab.LIBRARY -> MediaLibraryScreen(
    viewModel = remember { MediaLibraryViewModel(context) }
)
```

3. Remove now-unused imports `ClipVaultDownloadSection`, `ClipVaultDownloadViewModel` and `java.io.File` **only if** the compiler/IDE reports them unused. Unused imports are warnings in Kotlin; deleting them is cosmetic and optional.

4. Do not add `onOpenFile` / `onCompressVideo` parameters; the rewritten screen does not accept them.

**Verification**

```powershell
.\gradlew.bat :app:compileDebugKotlin
```

Expected: zero errors in `MainActivity.kt`, and the `when` is exhaustive over `HOME`, `DOWNLOADS`, `SETTINGS`, `LIBRARY`.

## A6 — Bottom bar LIBRARY branch

**File:** `app/src/main/java/io/github/ricker72/clipvault/ui/components/AppBottomBar.kt`

1. Add a fourth item between DOWNLOADS and SETTINGS:

```kotlin
BottomItem(
    tab = AppTab.LIBRARY,
    label = stringResource(R.string.tab_library),
    icon = painterResource(id = IconPack.favorites),
    selected = selected,
    onSelect = onSelect
)
```

2. Add the missing `when` branch:

```kotlin
AppTab.LIBRARY -> "tab_biblioteca"
```

`IconPack` has no dedicated library icon; `favorites` is acceptable. Do not add a new drawable in Plan A.

**Verification:** `.\gradlew.bat :app:compileDebugKotlin` — no non-exhaustive `when`.

## A-gates

Run from the repo root, one command at a time:

```powershell
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
```

Then install and smoke-test on the device:

```powershell
$adb = "C:\Users\samatha\AppData\Local\Android\Sdk\platform-tools\adb.exe"
& $adb install -r app\build\outputs\apk\debug\app-debug.apk
& $adb shell am force-stop io.github.ricker72.clipvault
& $adb shell am start -n io.github.ricker72.clipvault/.MainActivity
Start-Sleep -Seconds 5
& $adb logcat -d -s ClipVault AndroidRuntime:E | Select-Object -Last 80
```

Manual checks on the phone:

1. App opens on Home; no crash dialog.
2. Bottom bar shows Home, Downloads, Library, Settings.
3. Tapping Library shows the empty state (or existing records) without crashing.
4. Tapping each tab twice does not crash.

Evidence to paste into the run log: tail of each Gradle command, `adb devices`, `am start` output, and the `AndroidRuntime` logcat excerpt.

## Definition of done

- [ ] A0 snapshot exists (branch or copied tree).
- [ ] All 93 baseline errors are gone.
- [ ] `:app:compileDebugKotlin`, `:app:testDebugUnitTest`, `:app:assembleDebug` exit `0`.
- [ ] APK installed and launched on `V49HZHRWQG6LFUKF`.
- [ ] Library tab reachable; no `AndroidRuntime` fatal exception in logcat.
- [ ] `docs/goals/runs/<timestamp>-goal-a.md` written with pasted evidence.
- [ ] `docs/goals/INDEX.md` plan A status updated.

## Risks

| Risk | Mitigation |
| ---- | ---------- |
| `libffmpeg.so` is not executable because `extractNativeLibs` changed | Do not change `useLegacyPackaging` / `extractNativeLibs`; device evidence in `DEPENDENCIES.md` §5 proves the current packaging works. |
| `LD_LIBRARY_PATH` is wrong | Verify on device with `run-as ... ls` and the exact path from `DEPENDENCIES.md`. |
| FFmpeg output is empty for a corrupt/unsupported input | Plan A reports `Error` with the tail of the FFmpeg log; Plan B adds audio fallback. |
| Compressing into `getExternalFilesDir` still fails on a device with no external storage | Fallback to `context.filesDir` is already in the snippet; share is wired in Plan B. |
| `MediaLibraryScreen` must be `internal` | Public function + internal ViewModel is a compiler error; the plan requires `internal fun`. |

## Explicitly out of scope for A

- Real progress percentages, cancel responsiveness, temp+rename, `replaceOriginal`, audio fallback, sharing compressed files (Plan B).
- Share sheet, updater injection, WorkManager, library share/open from content URIs, NewPipe (Plan C).
- Release signing, lint, instrumented tests (Plan D).
