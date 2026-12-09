# Plan C — Share flow, resolvers, updater, WorkManager and library integration

Status: **DONE** (2026-12-09; C5 skipped, GPL-3.0 gate)
Owner: goal orchestrator (`/goal C`)
Depends on: Plan A green. C5 additionally requires a licensing decision.
Blocks: D
Files touched: share, resolvers, `App.kt`, worker, library, downloads, build files (C5 only)

## Goal

Fix the behavioral defects that survive a compiling build (see `00-diagnosis.md`, L1–L13):

- the share sheet actually resolves the shared link and enqueues real downloads;
- external-consent "Allow" re-runs the resolver instead of spinning forever;
- downloads started from the share sheet appear in Downloads/Library;
- yt-dlp updater is injected everywhere, and the registry only uses NewPipe for YouTube;
- WorkManager is not initialized twice, and one failing subsystem no longer hides the rest;
- library classification uses local file names, and Open/Share use content URIs;
- the direct yt-dlp download section has a real route and registers its results;
- dead duplicate resolver code is removed.

Tasks C1–C4 and C6–C8 add **no new dependency**. C5 is optional and GPL-gated.

## Preconditions

```powershell
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:testDebugUnitTest
```

Both exit `0`. Plan B is recommended but not strictly required; C must not be executed in parallel with B (both touch library/download UI).

## Task table

| Id | Owner | Files | Verification |
| -- | ----- | ----- | ------------ |
| C1 | `general` | `ui/share/ShareDownloadViewModel.kt`, `ui/share/ShareReceiverActivity.kt`, new `ui/share/ShareLinks.kt` | compile + unit test |
| C2 | `general` | `App.kt`, `service/ResolverSyncWorker.kt` | compile + device logcat |
| C3 | `general` | `data/PlatformResolvers.kt`, `ui/share/ShareReceiverActivity.kt`, `ui/HomeScreen.kt` | compile + unit |
| C4 | `general` | `data/YtDlpResolver.kt` (delete), `data/YtDlpMediaResolver.kt`, `data/PlatformResolvers.kt` | compile + `git grep` |
| C5 | **blocked** | `app/build.gradle.kts`, `proguard-rules.pro`, new `data/NewPipe*.kt` | only after GPL approval |
| C6 | orchestrator + `general` | `ui/settings/SettingsScreen.kt`, `ui/share/ShareDownloadViewModel.kt` | compile |
| C7 | `general` | `ui/library/MediaLibraryScreen.kt`, new `ui/library/LibraryActions.kt` | compile + device |
| C8 | `general` | `ui/downloads/DownloadsScreen.kt`, new `ui/downloads/DirectDownloadSection.kt`, `ui/downloads/ClipVaultDownloadViewModel.kt`, `res/xml/file_paths.xml` | compile + device |
| C9 | `general` | `test/.../ShareLinksTest.kt`, `test/.../ResolverSelectionTest.kt` | `:app:testDebugUnitTest` |
| C10 | orchestrator | none | C gates + manual checklist |

## C1 — Share sheet resolves and enqueues correctly

**Files**

- `app/src/main/java/io/github/ricker72/clipvault/ui/share/ShareDownloadViewModel.kt`
- `app/src/main/java/io/github/ricker72/clipvault/ui/share/ShareReceiverActivity.kt`
- New: `app/src/main/java/io/github/ricker72/clipvault/ui/share/ShareLinks.kt`

### C1.1 Remove the fake init resolve

In `ShareDownloadViewModel`:

- Delete the `init { viewModelScope.launch { resolve() } }` block and the private `resolve()` function. Initial state stays `ShareSheetUiState.Validating`.
- Keep `onRawText` public.

### C1.2 Re-resolve after external consent

Add fields:

```kotlin
private var lastLink: String? = null
private var lastPlatform: Platform? = null
```

Refactor the resolution body into:

```kotlin
private fun resolveLink(
    link: String,
    platform: Platform,
    allowExternal: Boolean
) {
    viewModelScope.launch {
        try {
            _uiState.value = ShareSheetUiState.Resolving
            val chain = registry.chain(platform)
            val outcome = if (allowExternal) {
                chain.resolveExternal(link)
            } else {
                chain.resolve(link, settings.externalFallback)
            }
            when (outcome) {
                is ResolveOutcome.Success -> _uiState.value = ShareSheetUiState.Ready(outcome.media, platform)
                ResolveOutcome.FallbackAvailable ->
                    _uiState.value = ShareSheetUiState.NeedsExternalConsent
                is ResolveOutcome.Failed ->
                    _uiState.value = ShareSheetUiState.Error(outcome.error.message ?: "Error al resolver")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.value = ShareSheetUiState.Error(e.message ?: "Error inesperado")
        }
    }
}
```

`onRawText(rawText)`:

```kotlin
fun onRawText(rawText: String) {
    val link = extractLink(rawText)
    if (link == null) {
        _uiState.value = ShareSheetUiState.Error(context.getString(R.string.share_invalid_url))
        return
    }
    val platform = detectPlatform(link) ?: run {
        _uiState.value = ShareSheetUiState.Error(context.getString(R.string.toast_link_error))
        return
    }
    lastLink = link
    lastPlatform = platform
    resolveLink(link, platform, allowExternal = false)
}
```

`onExternalConsent(true)`:

```kotlin
val link = lastLink
val platform = lastPlatform
if (link == null || platform == null) {
    _uiState.value = ShareSheetUiState.Error(context.getString(R.string.toast_link_error))
    return
}
resolveLink(link, platform, allowExternal = true)
```

`onExternalConsent(false)` keeps the current error behavior.

### C1.3 Register enqueued downloads

In `onQuickDownload`, replace both empty callbacks with:

```kotlin
onDownloadStarted = { platform, source, spec, preview, label ->
    DownloadRegistry.add(
        context,
        downloadRecord(
            platform = platform,
            source = source,
            label = label,
            preview = preview,
            labelSpec = spec
        )
    )
}
```

Add imports `DownloadRegistry` and `downloadRecord`.

Set `Enqueued` only when the use case reports success:

```kotlin
val started = useCase.enqueueVideo(...)
if (started) {
    _uiState.value = ShareSheetUiState.Enqueued(context.getString(R.string.share_enqueued_toast))
}
```

Do the same for audio. If `started == false`, leave the `Error` state set by `onError`.

Remove the dead `useCompress` variable (auto-compression is decision C6, not silently ignored).

### C1.4 Activity calls `onRawText`

In `ShareReceiverActivity`:

- Build the registry with the app updater:

```kotlin
val updater = (application as? App)?.getYtDlpUpdater()
val registry = PlatformResolverRegistry(updater = updater)
```

- Inside `ShareReceiverContent`, after creating the ViewModel:

```kotlin
LaunchedEffect(rawText, viewModel) { viewModel.onRawText(rawText) }
```

Do not call `onRawText` from `remember { }` (it would run during composition and repeat on recomposition).

### C1.5 Extract link parsing (for tests)

Create `ui/share/ShareLinks.kt`:

```kotlin
package io.github.ricker72.clipvault.ui.share

import io.github.ricker72.clipvault.data.extractSingleUrl
import io.github.ricker72.clipvault.data.extractTikTokUrl

internal fun extractShareLink(rawText: String): String? =
    extractSingleUrl(rawText) ?: extractTikTokUrl(rawText)
```

Use it from the ViewModel and test it in C9.

**Verification**

```powershell
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:testDebugUnitTest --tests "io.github.ricker72.clipvault.ui.share.*"
```

Device check: share a TikTok/YouTube link from another app → ClipVault; the sheet must leave the spinner and either show qualities or an error. Before C1 it spins forever.

## C2 — WorkManager and App initialization

**Files**

- `app/src/main/java/io/github/ricker72/clipvault/App.kt`
- `app/src/main/java/io/github/ricker72/clipvault/service/ResolverSyncWorker.kt`

### C2.1 One initialization path

`App` implements `Configuration.Provider`:

```kotlin
class App : Application(), Configuration.Provider {

    val ytDlpUpdater: YtDlpUpdater by lazy { YtDlpUpdater(this) }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(Log.DEBUG)
            .build()

    override fun onCreate() {
        super.onCreate()

        runCatching { YoutubeDL.getInstance().init(this) }
            .onFailure { Log.e("ClipVault", "yt-dlp init failed", it) }
        runCatching { FFmpeg.getInstance().init(this) }
            .onFailure { Log.e("ClipVault", "FFmpeg init failed", it) }
        runCatching { ResolverSyncWorker.register(this) }
            .onFailure { Log.e("ClipVault", "ResolverSyncWorker registration failed", it) }
    }

    internal fun getYtDlpUpdater(): YtDlpUpdater = ytDlpUpdater
}
```

- Delete the `WorkManager.initialize(...)` call and the `ResolverSyncWorker.init(context)` companion function.
- Keep `ResolverSyncWorker.register(...)` (it calls `WorkManager.getInstance(context)` only).
- The `try/catch` must be per subsystem: an FFmpeg failure must not prevent yt-dlp registration, and vice versa.
- `ytDlpUpdater` is `by lazy`, so `getYtDlpUpdater()` can never throw `UninitializedPropertyAccessException`.

### C2.2 Keep the worker honest

`doWork()` currently returns `failure` when `updateIfNeeded` returns false. `YtDlpUpdater.updateIfNeeded` returns `true` for "already up to date" and `false` only on real failure, so this is acceptable. Add a log line with the result; do not change the return contract.

**Verification**

```powershell
.\gradlew.bat :app:assembleDebug
& $adb install -r app\build\outputs\apk\debug\app-debug.apk
& $adb shell am start -n io.github.ricker72.clipvault/.MainActivity
Start-Sleep -Seconds 4
& $adb logcat -d -s ClipVault WorkManager:E AndroidRuntime:E | Select-Object -Last 80
```

Expected: no `IllegalStateException: WorkManager is already initialized`, no fatal exception, and the app still opens. The periodic job can take time to appear; check with:

```powershell
& $adb shell dumpsys jobscheduler | Select-String "io.github.ricker72.clipvault"
```

## C3 — Registry: inject updater, YouTube-only NewPipe

**File:** `app/src/main/java/io/github/ricker72/clipvault/data/PlatformResolvers.kt`
**Also:** `ui/share/ShareReceiverActivity.kt` (done in C1), `ui/HomeScreen.kt` (already passes `updater`; verify only).

Change the registry constructor and chain:

```kotlin
internal class PlatformResolverRegistry(
    private val youtube: YouTubeResolver = YouTubeResolver(),
    private val tiktokOwn: PlatformResolver = TikTokNativeResolver(),
    private val facebookOwn: PlatformResolver = FacebookNativeResolver(),
    private val newPipe: PlatformResolver? = null,
    private val ytDlp: PlatformResolver? = null,
    private val tiktokExternal: PlatformResolver? = null,
    private val facebookExternal: PlatformResolver? = null,
    private var updater: YtDlpUpdater? = null
) {
    fun primary(platform: Platform): PlatformResolver = when (platform) {
        Platform.TIKTOK -> tiktokOwn
        Platform.YOUTUBE -> youtube
        Platform.FACEBOOK -> facebookOwn
    }

    fun chain(platform: Platform): ResolverChain = ResolverChain(
        platform = platform,
        // `newPipe` es nullable: usa `?.takeIf`, no `takeIf`.
        newPipe = newPipe?.takeIf { platform == Platform.YOUTUBE },
        own = primary(platform),
        ytDlp = ytDlp ?: YtDlpMediaResolver(updater),
        external = external(platform),
        updater = updater
    )

    fun setUpdater(updater: YtDlpUpdater) {
        this.updater = updater
    }
}
```

Key points:

- `newPipe` defaults to `null` until C5.
- `ytDlp` is built per chain from the **current** updater, so `setUpdater` actually works. Remove the old no-op comment.
- `updater` is non-null in the default path (`HomeScreen`), and nullable in tests.
- Do not apply `newPipe` to TikTok/Facebook; that was a real defect (the stub fails and slows every resolve).

`HomeScreen` already does:

```kotlin
val updater = if (appContext is App) appContext.getYtDlpUpdater() else null
val registry = remember(...) { PlatformResolverRegistry(..., updater = updater) }
```

No change is required beyond confirming it compiles against the new constructor (named argument `updater` still exists).

**Verification:** `:app:compileDebugKotlin` exits `0`; `ResolverChainTest` still passes (it calls `ResolverChain` directly).

## C4 — Remove the duplicate yt-dlp resolver

**Files**

- Delete: `app/src/main/java/io/github/ricker72/clipvault/data/YtDlpResolver.kt`
- Edit: `app/src/main/java/io/github/ricker72/clipvault/data/YtDlpMediaResolver.kt`

`YtDlpResolver.kt` is unused and duplicates the JSON parsing of `YtDlpMediaResolver`. It also owns `internal data class YtDlpFormat` (line 184), which the other file uses.

1. Move `YtDlpFormat` into `YtDlpMediaResolver.kt` (top-level, same package, same fields).
2. Check for other declarations in `YtDlpResolver.kt` before deleting (run `git grep`).
3. Delete the file.
4. Confirm no reference remains:

```powershell
git grep -n "YtDlpResolver"
```

Expected: no matches in `app/src` (docs may mention it).

**Verification:** `:app:compileDebugKotlin` + `:app:testDebugUnitTest` exit `0`.

## C5 — NewPipeExtractor (optional, **GPL-3.0 gate**)

> **Do not execute C5** unless the user explicitly accepts that ClipVault would be distributed under GPL-3.0 (the repository currently says MIT). Record the approval in the run log. Without approval, skip C5; `newPipe` stays `null` and the chain works via OWN + yt-dlp.

### C5.1 Dependency

`settings.gradle.kts` already has `maven { url = uri("https://jitpack.io") }`.

In `app/build.gradle.kts`:

```kotlin
android {
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("com.github.teamnewpipe:NewPipeExtractor:v0.24.6")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.5")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
}
```

Verified facts: JitPack POM `200`, jar `648,745` bytes, Gradle module `200`; `desugar_jdk_libs_nio` release `2.1.5`. The old commented coordinate in `app/build.gradle.kts` is wrong and must be removed.

`app/proguard-rules.pro`:

```proguard
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.tools.**
```

### C5.2 Downloader

Create `data/NewPipeDownloader.kt`:

```kotlin
package io.github.ricker72.clipvault.data

import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response

internal class NewPipeDownloader(
    private val client: OkHttpClient = OkHttpClient()
) : Downloader() {

    override fun execute(request: Request): Response {
        val body = request.dataToSend()?.toRequestBody(null)
        val http = okhttp3.Request.Builder()
            .url(request.url())
            .method(request.httpMethod(), body)
            .apply { request.headers().forEach { (key, values) -> header(key, values.joinToString(",")) } }
            .build()

        client.newCall(http).execute().use { response ->
            val text = response.body?.string().orEmpty()
            return Response(
                response.code,
                response.message,
                response.headers.toMultimap(),
                text,
                response.request.url.toString()
            )
        }
    }
}
```

### C5.3 Resolver

Replace `NewPipeMediaResolver` with a real YouTube-only implementation (keep the class name so C3 wiring only changes the default):

```kotlin
internal class NewPipeMediaResolver : PlatformResolver {

    override suspend fun resolve(url: String): DownloadMedia = withContext(Dispatchers.IO) {
        ensureInitialized()
        val service = NewPipe.getService(ServiceId.YOUTUBE)
        val info = StreamInfo.getInfo(service, url)

        val audio = info.audioStreams.maxByOrNull { it.averageBitrate }
        val progressive = info.videoStreams.filterNot { it.isVideoOnly }
            .maxByOrNull { it.height }
        val adaptive = info.videoStreams.filter { it.isVideoOnly }
            .sortedByDescending { it.height }

        fun link(stream: org.schabi.newpipe.extractor.stream.Stream): String =
            if (stream.isUrl) stream.content else stream.url

        val qualities = buildList {
            adaptive.forEach { video ->
                audio?.let {
                    add(
                        VideoQuality(
                            label = video.resolution,
                            height = video.height,
                            videoUrl = link(video),
                            audioUrl = link(it),
                            sizeBytes = 0L
                        )
                    )
                }
            }
            progressive?.let {
                add(VideoQuality(label = it.resolution, height = it.height, videoUrl = link(it)))
            }
        }.distinctBy { it.height }.sortedByDescending { it.height }

        val thumbnail = info.thumbnails.maxByOrNull { it.height }?.url
        DownloadMedia(
            videoUrl = qualities.firstOrNull()?.videoUrl,
            previewUrl = thumbnail,
            posterUrl = thumbnail,
            mp3Url = audio?.let { link(it) },
            audioExtension = audio?.format?.suffix ?: "m4a",
            title = info.name,
            author = info.uploaderName,
            duration = null,
            videoWidth = info.videoStreams.maxByOrNull { it.height }?.width ?: 0,
            videoHeight = info.videoStreams.maxByOrNull { it.height }?.height ?: 0,
            videoQualities = qualities
        )
    }

    private fun ensureInitialized() {
        if (initialized) return
        synchronized(LOCK) {
            if (initialized) return
            NewPipe.init(
                NewPipeDownloader(),
                Localization.fromLocale(java.util.Locale.getDefault())
            )
            initialized = true
        }
    }

    private companion object {
        private val LOCK = Any()
        @Volatile private var initialized = false
    }
}
```

`StreamInfo.getInfo` is a static helper (verified in the jar). `info.name` may throw `ParsingException`; catch it and use `null` via `runCatching`.

### C5.4 Wiring

In `PlatformResolverRegistry`, set `newPipe` default back to `NewPipeMediaResolver()`. C3 already restricts it to YouTube.

### C5.5 PoToken risk

NewPipeExtractor v0.24.6 exposes `YoutubeStreamExtractor.setPoTokenProvider(PoTokenProvider)` and `setFetchIosClient(boolean)`. Without a PoToken provider, some YouTube videos return no playable streams or 403. Do **not** fake a provider. Accept that YouTube may fall back to yt-dlp, which is exactly what the chain is for. Record this in the run log.

### C5.6 Verification

```powershell
.\gradlew.bat :app:dependencies --configuration debugRuntimeClasspath | Select-String "NewPipeExtractor|desugar_jdk_libs_nio|jsoup|rhino"
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

Device: resolve 3 public YouTube URLs on Home; at least one must use OWN or YTDLP and the app must not crash if NewPipe fails.

## C6 — The auto-compress preference is not implemented (decision)

`AppSettings.shareSheetAutoCompressDefault` and `SettingsScreen` expose "Comprimir videos al compartir", but nothing compresses downloads. `ShareDownloadViewModel` had a dead `useCompress` flag.

Choose one, record it in the run log:

**Option C6a (recommended for this cycle): disable honestly.**

- In `SettingsScreen`, set the switch `enabled = false` and change the summary to `pref_share_auto_compress_unavailable` ("Disponible en una próxima versión").
- Keep reading/writing the preference so no settings migration is needed.
- Do not claim compression in the share flow.

**Option C6b: implement it (larger scope).**

- Add an `AutoCompressWorker` that runs after a `HdDownloadService`/`DownloadManager` completion, compresses with `VideoCompressor`, replaces the file atomically, and updates `DownloadRegistry` (`localUri`/`fileName`).
- This needs a new notification channel path, WorkManager chaining and its own device test. Do not start it inside Plan C unless the user approves the scope.

## C7 — Library Open/Share with content URIs

**Files**

- `ui/library/MediaLibraryScreen.kt`
- New: `ui/library/LibraryActions.kt`
- `res/xml/file_paths.xml` already extended in Plan B; verify it has `<external-path name="clipvault_downloads" path="Download/clipvault/">` and `<cache-path>`.

`MediaLibraryViewModel.shareRecord` returns `localUri`, which can be `content://`, `file://` or a path. Never hand a `file://` URI to another app (Android 7+ throws `FileUriExposedException`).

Create `LibraryActions.kt`:

```kotlin
internal fun shareableLibraryUri(context: Context, raw: String?): Uri? {
    if (raw.isNullOrBlank()) return null
    val uri = Uri.parse(raw)
    if (uri.scheme == "content") return uri

    val file = File(uri.path ?: raw)
    if (!file.isFile) return null

    return runCatching {
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }.getOrElse {
        // Outside the configured FileProvider roots: copy to cache and share that.
        val dir = File(context.cacheDir, "library_share").apply { mkdirs() }
        val copy = File(dir, file.name)
        file.copyTo(copy, overwrite = true)
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", copy)
    }
}

internal fun shareLibraryRecord(context: Context, record: DownloadRecord, title: String) {
    val uri = shareableLibraryUri(context, record.lastSnapshot?.localUri) ?: return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = record.preview.format.mimeType()
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
}

private fun DownloadFormat.mimeType(): String = when (this) {
    DownloadFormat.VIDEO -> "video/*"
    DownloadFormat.IMAGE -> "image/*"
    DownloadFormat.AUDIO -> "audio/*"
}
```

Add a **Share** button to the library row (test tag `library_share`) calling `shareLibraryRecord`. Keep **Open** using `openDownloadedFile`, which already queries DownloadManager for System downloads and accepts HD content URIs.

`file_paths.xml` covers `Download/clipvault/`, app `files/`, `cache/` and `Movies/compressed/`; the copy-to-cache fallback guarantees any other location works.

**Verification:** device: Library → Share a downloaded video → chooser appears and the target app can read it; Open still works. No `FileUriExposedException` in logcat.

## C8 — Route and register the direct yt-dlp download section

**Files**

- `ui/downloads/DownloadsScreen.kt`
- New: `ui/downloads/DirectDownloadSection.kt`
- `ui/downloads/ClipVaultDownloadViewModel.kt`
- `res/xml/file_paths.xml` (already updated)

`ClipVaultDownloadSection` is currently unreachable (it was pasted inside the HOME `when` branch). Give it a real home at the top of the Downloads tab and register its output.

1. In `DownloadsScreen`, render a collapsible section above the list:

```kotlin
var directExpanded by rememberSaveable { mutableStateOf(false) }
val directViewModel = remember { ClipVaultDownloadViewModel() }
val outputDir = remember {
    File(context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir, "direct")
        .apply { mkdirs() }
}
```

Render `DirectDownloadSection(expanded, onToggle, viewModel = directViewModel, outputDir = outputDir, onCompleted = { files -> ... })`.

2. Change `ClipVaultDownloadViewModel.startDownload` to report the produced files. `YoutubeDL.execute` does not return a file list, so after completion scan `outputDir` for files modified after `startedAt`:

```kotlin
private fun producedFiles(dir: File, since: Long): List<File> =
    dir.listFiles()?.filter { it.isFile && it.lastModified() >= since }.orEmpty()
```

Expose a callback/state `Completed(files: List<File>)` instead of just `outputDirPath`. Keep it **additive** so no other construction site breaks:

```kotlin
// ui/downloads/DownloadUiState.kt
data class Completed(
    val outputDirPath: String,
    val files: List<File> = emptyList()
) : DownloadUiState
```

Then in `ClipVaultDownloadSection` the `is DownloadUiState.Completed ->` branch (line 93) receives `files`; display the count (`"<n> archivo(s)"`) instead of only the directory path. The only construction site is `ClipVaultDownloadViewModel` line 46, which becomes `Completed(outputDir.absolutePath, producedFiles(outputDir, startedAt))`.

3. Register each file as a completed HD-style record:

```kotlin
val id = "direct:${file.absolutePath}"
val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
// El registro necesita una Platform persistida; usa la del enlace pegado
// y TIKTOK solo como último recurso (no existe un valor "neutral").
val platform = detectPlatform(sourceUrl) ?: Platform.TIKTOK
DownloadRegistry.add(
    context,
    downloadRecord(
        platform = platform,
        source = DownloadSource.Hd(id),
        label = file.name,
        preview = DownloadPreview(
            format = if (file.extension.lowercase() in setOf("mp3", "m4a", "opus", "ogg", "wav")) DownloadFormat.AUDIO else DownloadFormat.VIDEO,
            title = file.nameWithoutExtension
        ),
        labelSpec = DownloadLabelSpec.Legacy(file.name)
    ).copy(
        lastSnapshot = DownloadSnapshot(
            status = DownloadManager.STATUS_SUCCESSFUL,
            progress = 100,
            bytes = file.length(),
            total = file.length(),
            fileName = file.name,
            localUri = uri.toString(),
            phase = DownloadPhase.DONE
        )
    )
)
```

`Platform.fromLabel` no existe: usa `detectPlatform(sourceUrl) ?: Platform.TIKTOK` (la URL que el usuario pegó en la sección directa). No inventes un valor nuevo del enum: cambiaría el códec de persistencia (`DownloadRecordCodec`).

`DownloadSource.Hd(id)` with a `direct:` prefix is a bridge: `openDownloadedFile` uses the content URI for HD, so Open/Share work. Canceling a finished record is not offered by the UI; do not call `HdDownloadRepository.cancel` for these records.

4. Translate the hardcoded Spanish strings in `ClipVaultDownloadSection` (`"Enlace de YouTube/TikTok/Facebook"`, `"Descargar en ClipVault"`, `"Cancelar"`, `"Guardado en..."`, `"Reintentar"`, `"Descartar"`) into `R.string` keys in `values` and `values-es`.

**Required imports in `DirectDownloadSection.kt`:** `android.app.DownloadManager`, `android.os.Environment`, `androidx.core.content.FileProvider`, `java.io.File`, and from `io.github.ricker72.clipvault.data`: `DownloadFormat`, `DownloadLabelSpec`, `DownloadPhase`, `DownloadPreview`, `DownloadRegistry`, `DownloadSnapshot`, `DownloadSource`, `Platform`, `detectPlatform`, `downloadRecord`.

**Verification:** device: Downloads → expand direct section → paste a short public URL → download → after completion the file appears in the Downloads list, Open and Share work, and it also appears in Library under the right category.

## C9 — Tests

**File 1:** `app/src/test/java/io/github/ricker72/clipvault/ui/share/ShareLinksTest.kt`

- `extractShareLink("mira esto https://www.tiktok.com/@a/video/123?is_from_webapp=1")` returns the TikTok URL.
- `extractShareLink("https://youtu.be/abc123")` returns the YouTube URL.
- `extractShareLink("no hay enlace")` returns `null`.
- Text with trailing punctuation keeps a valid URL (match the behavior of the existing `extractSingleUrl` tests; do not change the production parser to satisfy a new test).

**File 2:** `app/src/test/java/io/github/ricker72/clipvault/data/ResolverSelectionTest.kt`

Extract a pure helper in `PlatformResolvers.kt`:

```kotlin
internal fun newPipeFor(platform: Platform, newPipe: PlatformResolver?): PlatformResolver? =
    newPipe?.takeIf { platform == Platform.YOUTUBE }
```

Use it in `chain(...)` and test all three platforms (YouTube keeps it, TikTok/Facebook return null).

Run:

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

Do **not** claim the share ViewModel is unit-tested: it needs Android `Context` (or Robolectric/coroutines-test, which are not dependencies). Its verification is the device checklist in C10.

## C10 — Gates and manual checklist

```powershell
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
```

Device:

1. Share a YouTube link into ClipVault → resolves or shows a clear error (never an infinite spinner).
2. Share a link that requires consent → Allow → resolves (no infinite spinner).
3. Accept consent → the download appears in Downloads and Library.
4. Force-stop the app, relaunch: no `WorkManager is already initialized` crash; app opens.
5. Library: category filter, search, Open, Share, Remove (registry only).
6. Direct download section: paste URL → download → appears in list; no crash.
7. `adb logcat -d -s ClipVault AndroidRuntime:E` shows no fatal exception.

## Definition of done

- [ ] C1–C4, C6, C7, C8, C9 checked (C5 only with written GPL approval).
- [ ] No infinite spinner in the share flow.
- [ ] Shared downloads visible in Downloads/Library.
- [ ] Updater injected from both `HomeScreen` and `ShareReceiverActivity`.
- [ ] NewPipe is YouTube-only (or absent).
- [ ] No duplicate yt-dlp resolver.
- [ ] WorkManager initializes exactly once.
- [ ] Library Share uses `content://`.
- [ ] Run log written; INDEX status updated.

## Risks

| Risk | Mitigation |
| ---- | ---------- |
| NewPipe v0.24.6 needs a PoToken provider for some videos | Chain falls back to yt-dlp; do not fake PoToken. Record it. |
| GPL contamination | C5 is blocked by default; keep `newPipe = null` without approval. |
| `Platform` has no neutral value for direct downloads | Use URL-detected platform with a documented fallback; do not change the persisted enum. |
| `FileProvider` rejects a path | The copy-to-cache fallback guarantees a shareable URI. |
| WorkManager `Configuration.Provider` property name differs in 2.9 | Verify by compiling; if the interface expects `getWorkManagerConfiguration()`, override that method instead. |
| Share flow network calls make tests flaky | Device manual checklist, no network unit tests. |
