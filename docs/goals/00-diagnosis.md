# 00 — Diagnosis of the 93 compiler errors (read-only)

Date: 2026-12-08. This document is evidence-based: it comes from a real Gradle compile, not from reading code alone.

## How the baseline was produced

```powershell
.\gradlew.bat :app:compileDebugKotlin
```

Result: **exit code 1**, `BUILD FAILED in 1m 33s`, **93 `e:` lines**. Full log: `compile2.log`; cleaned error list: `errs_clean.txt`.

Errors per file:

| File | Errors | Nature |
| ---- | -----: | ------ |
| `app/src/main/java/io/github/ricker72/clipvault/ui/library/MediaLibraryScreen.kt` | 57 | File is a copy of the compression sheet without its imports/parameters |
| `app/src/main/java/io/github/ricker72/clipvault/ui/library/MediaLibraryViewModel.kt` | 15 | Missing `flow.update` import + internal type exposure |
| `app/src/main/java/io/github/ricker72/clipvault/MainActivity.kt` | 15 | Broken `when(tab)` + wrong `MediaLibraryScreen` API |
| `app/src/main/java/io/github/ricker72/clipvault/ui/compress/CompressVideoSheet.kt` | 4 | Wrong imports + wrong `viewModel.compress` arity |
| `app/src/main/java/io/github/ricker72/clipvault/data/VideoCompressor.kt` | 2 | Calls FFmpeg methods that do not exist |
| **Total** | **93** | 5 files |

## Root cause 1 — `MediaLibraryScreen.kt` is not a library screen (57 errors)

The file is a verbatim copy of `CompressVideoSheet`'s body (the `CompressionUiState` `when`, the preset picker, the success/error sheets) renamed to `MediaLibraryScreen` with a different parameter list. The copies lost the parts that made the original compile.

| Lines | Error | Root cause |
| ----- | ----- | ---------- |
| 14 | `GridCells` unresolved | Imported from `androidx.compose.foundation.lazy`; correct package is `androidx.compose.foundation.lazy.grid` |
| 15 | `LazyVerticalGrid` unresolved | Same wrong package |
| 38, 57 | `collectAsStateWithLifecycle` unresolved | Imported from `androidx.lifecycle`; correct package is `androidx.lifecycle.compose` |
| 41, 62, 79, 127, 173 | `CompressionUiState` unresolved | Imported from `io.github.ricker72.clipvault.data`; it lives in `io.github.ricker72.clipvault.ui.compress` |
| 61 | `state` unresolved; "Only expressions are allowed in this context" | Invalid syntax `when (state = uiState)` — assignment instead of `when (val state = uiState)` |
| 74 | `compress` / `inputFile` unresolved | The copied body references parameters that `MediaLibraryScreen` does not have |
| 94, 100, 107, 142, 153, 188, 196, 229, 235, 245, 283, 287, 311 | `Spacer` unresolved | Missing `androidx.compose.foundation.layout.Spacer` import |
| 108, 154, 248, 289 | `Row` unresolved | Missing `androidx.compose.foundation.layout.Row` import |
| 135, 222 | `verticalScroll` / `rememberScrollState` unresolved | Missing foundation imports |
| 313 | `Button` unresolved | Missing `androidx.compose.material3.Button` import |
| 96, 102, 113, 146–148, 190 | `state` unresolved | Cascade: the `when` subject never binds a state |
| 112, 115, 117, 158, 163, 258, 262, 293, 297, 320–323 | "@Composable invocations can only happen…" | Cascade: those calls sit in a non-composable/invalid context created by the broken `when` |
| 118 | `cancelCompression` unresolved | There is no `VideoCompressionViewModel` in this scope |
| 198 | `reset` unresolved | Same |

**Verdict:** do not patch 57 lines. Replace the file with a real media-library screen (plan A, task A4). The file is WIP, not user-finished work, and it duplicates `CompressVideoSheet`.

## Root cause 2 — `MediaLibraryViewModel.kt` (15 errors)

| Lines | Error | Root cause |
| ----- | ----- | ---------- |
| 38, 51, 58 | `Unresolved reference 'update'` | Missing `import kotlinx.coroutines.flow.update` |
| 38, 39, 51, 52, 58, 59 | `Cannot infer type` / `Unresolved reference 'copy'` | Cascades of the missing `update` |
| 23, 24, 25, 64, 69, 74 | "public exposes its internal parameter/return type `DownloadRecord`" | `MediaLibraryUiState` and `MediaLibraryViewModel` are `public`, but `DownloadRecord` is `internal` |

**Verdict:** add the import, make the state and the ViewModel `internal` (they are only used inside this app module). Also fix the classification input while there: `classifyMediaRecord(filePath = record.preview.videoUrl)` treats a remote/signed URL as a local path.

## Root cause 3 — `MainActivity.kt` (15 errors)

| Lines | Error | Root cause |
| ----- | ----- | ---------- |
| 302–306 | `val downloadViewModel = …` and `ClipVaultDownloadSection(…)` appear **directly inside** the `when (tab)` block | The WIP pasted a section body into the `HOME` branch instead of giving it a route |
| 292 | `'when' expression must be exhaustive` | The malformed `when` prevents the parser from seeing `DOWNLOADS`/`LIBRARY` branches |
| 308, 308, 308 | `Unresolved reference 'AppTab'`; "Expecting an element" ×2 | Syntax cascade: after the stray statements, the next branch is unparseable |
| 327, 330 | `No parameter with name 'onOpenFile'` / `'onCompressVideo'`; `No value passed for parameter 'outputDir'` | `MediaLibraryScreen(viewModel, outputDir, modifier)` does not accept those callbacks |
| 327, 330 | `Cannot infer type for this parameter` ×2 | Cascades of the unknown parameters |
| 331 | `Unresolved reference 'viewModel'`, `'CompressionPreset'` | The lambda references a ViewModel that is not in scope and a preset that is not imported |

**Verdict:** remove the inserted section from `HOME`, define the `LIBRARY` branch against the real `MediaLibraryScreen(viewModel)` API, and do not invent callbacks. `ClipVaultDownloadSection` gets its own home in plan C.

Latent (not reported because the parse stopped): `AppBottomBar.kt`'s `AppTab.testTag` `when` has no `LIBRARY` branch, so fixing `MainActivity` would immediately surface a new non-exhaustive `when`. Plan A fixes it in the same pass.

## Root cause 4 — `CompressVideoSheet.kt` (4 errors)

| Line | Error | Root cause |
| ---- | ----- | ---------- |
| 4 | `animateFloatAsState` unresolved | Imported from `androidx.compose.animation`; the correct package is `androidx.compose.animation.core`. The import is also unused. |
| 40 | `CompressionUiState` unresolved | Imported from `data`; it is defined in the same package (`ui.compress`), so the import is wrong/removable |
| 75 | Argument type mismatch (×2) | Calls `viewModel.compress(inputFile, selectedPreset, replaceOriginal)`, but the real API is `compress(inputFile: File, outputFile: File, preset: CompressionPreset)` |

**Verdict:** fix imports and compute an output file. The `replaceOriginal` toggle has no implementation today; plan A removes the misleading control and plan B restores it with an atomic replace.

## Root cause 5 — `VideoCompressor.kt` (2 errors)

| Line | Error | Root cause |
| ---- | ----- | ---------- |
| 47 | `Unresolved reference 'execute'` | `com.yausername.ffmpeg.FFmpeg` 0.17.2 exposes only `init(Context)` and `getInstance()` |
| 60 | `Unresolved reference 'kill'` | Same; there is no process API on that class |

**Verified with `javap`** (`C:\Program Files\Java\jdk-17\bin\javap.exe -classpath <ffmpeg aar classes.jar> com.yausername.ffmpeg.FFmpeg`):

```text
public final class com.yausername.ffmpeg.FFmpeg {
  public static final com.yausername.ffmpeg.FFmpeg INSTANCE;
  public final synchronized void init(android.content.Context);
  public static final com.yausername.ffmpeg.FFmpeg getInstance();
}
```

**Verdict:** there is no FFmpeg Java executor in this artifact. The supported path here is to execute `nativeLibraryDir/libffmpeg.so` with `LD_LIBRARY_PATH` pointing at the unpacked `usr/lib`. This was proven on the device (ffmpeg 7.0.1, `libx264`, `aac`; full evidence in `DEPENDENCIES.md` §5).

## Latent defects found during review (compile clean is not enough)

These are not in the 93 errors. They are the reason plans B and C exist.

| # | Defect | Evidence | Impact | Plan |
| - | ------ | -------- | ------ | ---- |
| L1 | The share sheet never resolves anything | `ShareDownloadViewModel.init` calls `resolve()`, which only sets `Resolving`; nothing ever calls `onRawText` | Share sheet spins forever | C1 |
| L2 | Accepting external fallback does nothing | `onExternalConsent(true)` only sets `Resolving` | Permanent spinner after consent | C1 |
| L3 | Share downloads never appear in Downloads/Library | `onDownloadStarted = { _, _, _, _, _ -> }` and `Enqueued` is set unconditionally | Silent loss of the download record | C1 |
| L4 | yt-dlp updater is never injected from the share path | `ShareReceiverActivity` builds `PlatformResolverRegistry()` without `updater`; `PlatformResolverRegistry.setUpdater` is a no-op | Extractor self-healing never runs in the share flow | C1 |
| L5 | `NewPipeMediaResolver` always fails | It constructs an empty `DownloadMedia` and throws `error_no_downloadable_media` | Dead first link in every chain (just slower) | C4/C5 |
| L6 | NewPipeExtractor is GPL-3.0 | Its POM declares GPL-3.0; this repo advertises MIT | Licensing obligation for distributed APKs | C5 (blocked) |
| L7 | WorkManager may be initialized twice | `ResolverSyncWorker.init` calls `WorkManager.initialize` unconditionally; App calls it in `onCreate` | `IllegalStateException`, swallowed by App's catch-all, worker never registered | C2 |
| L8 | App hides initialization failures | One `try` wraps FFmpeg, yt-dlp, updater and worker | A worker failure can silently skip all later setup; `ytDlpUpdater` stays uninitialized | C2 |
| L9 | Library classification uses a remote URL as a file path | `classifyMediaRecord(filePath = record.preview.videoUrl)` | Signed URLs/query strings misclassify audio/video | C3 |
| L10 | The download section writes to `cacheDir` | `MainActivity` passed `File(context.cacheDir, "clipvault_downloads")` | OS can delete downloads | C3 |
| L11 | Two yt-dlp resolvers duplicate parsing | `YtDlpResolver` and `YtDlpMediaResolver` implement the same JSON parsing; the former is unused | Divergence and double maintenance | C4 |
| L12 | `replaceOriginal` has no implementation | Only a UI switch exists | Toggle would lie to the user | A/B |
| L13 | FileProvider cannot share compressed files | `res/xml/file_paths.xml` only exposes `Download/clipvault/` | `IllegalArgumentException` when sharing from `filesDir` | B |
| L14 | Release build is silently debug-signed | `release-signing.properties` is absent; `app/build.gradle.kts` falls back to the debug config | Release evidence cannot claim a production signature | D |
| L15 | Gradle 9.0.0 + AGP 8.7.2 is not an officially supported pair | Direct observation: it configures and compiles, but it is outside the AGP support matrix | Future Gradle tasks could break | D (risk) |

## What is *not* wrong

- The deleted `SsstikRepository.kt`, `FacebookResolver.kt` and their tests are not referenced by the remaining source (the compiler would have reported them). The plans do not restore them.
- `DownloadMedia`, `DownloadPreview`, `DownloadRecord`, `DownloadRegistry`, `QuickEnqueueUseCase` and the existing resolver chain parse/compile; the resolver defects above are behavioral, not type errors.
- The Kotlin/Compose versions and `compileSdk 35` are consistent with the installed SDK.
- `gradle/wrapper` and `settings.gradle.kts` need no changes for plans A–C (JitPack is already declared).

## Error-to-plan mapping

| Root cause | Plan A task | Plan B task | Plan C task |
| ---------- | ----------- | ----------- | ----------- |
| MediaLibraryScreen copy | A4 (replace file) | B4 (add compress action) | C3 (wire registry/open/share) |
| MediaLibraryViewModel | A3 (import + visibility) | B2/B4 (compression hooks) | C3 (classification fix) |
| MainActivity `when` | A5 | — | C3 (library state) |
| CompressVideoSheet | A2 | B3 (progress/share/replace) | — |
| VideoCompressor API | A1 (process runner) | B1 (progress/retry/atomic) | — |
| AppBottomBar latent `when` | A6 | — | — |
| Share/updater/WorkManager defects | — | — | C1, C2 |
| NewPipe/GPL defect | — | — | C4 (remove) or C5 (GPL) |

## Reproduce / refresh this diagnosis

```powershell
.\gradlew.bat :app:compileDebugKotlin 2>&1 | Tee-Object -FilePath compile2.log
Select-String -Path compile2.log -Pattern "^e: " | ForEach-Object { $_.Line } | Set-Content errs_clean.txt
```

Do not edit source in diagnose mode. If the error count changes, update this file and re-derive the plan tasks before executing.
