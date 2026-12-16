# Refactor Campaign — ClipVault Compliance Plan

## Goal
Bring ClipVault into compliance with AGENTS.md without changing runtime behavior, while strictly respecting all non-negotiable constraints.

## Non-Negotiable Constraints (DO NOT TOUCH)
- FacebookUrlNormalizer (share URLs /share/p|v|r/, fb.watch/)
- TikTokUrlNormalizer (vm.tiktok.com/, vt.tiktok.com/, tiktok.com/t/)
- yt-dlp per-platform branches (YouTube, Facebook, TikTok)
- ACTION_VIEW host filters on share receiver
- requiresCookies flag and its handling
- MediaSourceResolver / Model A vs Model B protection logic
- Do NOT remove `<data android:host="...">` from ACTION_VIEW filters
- Do NOT remove `<data android:host="...">` from ACTION_SEND ONLY IF already absent
- Do NOT touch yt-dlp wrapper, youtubedl-android usage, OkHttp config
- Do NOT reorder resolver chains

---

## Phase 1: String Resources & Hardcoded Text (Safe, No Behavior Change)

### 1.1 ClipVaultDownloadViewModel.kt — Move hardcoded strings to resources
**File:** `app/src/main/java/io/github/ricker72/clipvault/ui/downloads/ClipVaultDownloadViewModel.kt`
**Lines:** 34, 59, 74
**Changes:**
- Line 34: `"Enlace inválido"` → `R.string.direct_download_invalid_url`
- Line 59: `"Descargando…"` → `R.string.direct_download_status_downloading`
- Line 74: `"Error desconocido"` → `R.string.direct_download_unknown_error`

**New string resources needed in `values/strings.xml`:**
```xml
<string name="direct_download_invalid_url">Invalid link</string>
<string name="direct_download_status_downloading">Downloading…</string>
<string name="direct_download_unknown_error">Unknown error</string>
```
And Spanish equivalents in `values-es/strings.xml`.

**Signatures:** No signature changes (internal implementation only).

---

### 1.2 ClipVaultDownloadViewModel.kt — Extract producedFiles to shared utility
**File:** `app/src/main/java/io/github/ricker72/clipvault/ui/downloads/ClipVaultDownloadViewModel.kt`
**Lines:** 79-82
**Changes:** Move `producedFiles` to `DownloadActions.kt` as `internal fun producedFiles(dir: File, since: Long): List<File>` for reuse in `DownloadsScreen.kt` (which has duplicate logic).

**Signatures:** 
- New: `internal fun producedFiles(dir: File, since: Long): List<File>` in `DownloadActions.kt`
- Remove private `producedFiles` from `ClipVaultDownloadViewModel`

---

## Phase 2: Visibility & Consistency (Safe, No Behavior Change)

### 2.1 ClipVaultDownloadSection.kt — Add `internal` modifier
**File:** `app/src/main/java/io/github/ricker72/clipvault/ui/downloads/ClipVaultDownloadSection.kt`
**Line:** 32
**Change:** `@Composable fun ClipVaultDownloadSection` → `@Composable internal fun ClipVaultDownloadSection`
**Rationale:** Consistency with all other composables in the codebase (HomeScreen, MediaLibraryScreen, DownloadsScreen, etc. are all `internal`).

**Signatures:** Visibility change only; no callers outside module.

---

### 2.2 MainActivity.kt — Fix double VaultLockController creation
**File:** `app/src/main/java/io/github/ricker72/clipvault/MainActivity.kt`
**Lines:** 109, 367-368
**Changes:**
- Line 109: Keep `private val vaultLockController = VaultLockController()`
- Lines 367-368: Remove `val lockController = vaultLockController ?: remember { VaultLockController() }` and use `vaultLockController` directly
- Line 368: `val vaultLocked by vaultLockController.locked.collectAsStateWithLifecycle()`

**Signatures:** No signature changes; internal logic only.

---

## Phase 3: Dead Code & Unused Imports (Safe, No Behavior Change)

### 3.1 Remove unused imports across codebase
**Files to scan and clean:**
- `app/src/main/java/io/github/ricker72/clipvault/ui/downloads/ClipVaultDownloadViewModel.kt` — Check `java.util.UUID` usage (used for processId)
- `app/src/main/java/io/github/ricker72/clipvault/ui/downloads/ClipVaultDownloadSection.kt` — Check all imports
- `app/src/main/java/io/github/ricker72/clipvault/ui/player/VideoPlayerScreen.kt` — Check `@Suppress("UNCHECKED_CAST")` necessity
- All other .kt files for unused imports (run `ktlint` or IDE inspection)

**Verification:** `:app:compileDebugKotlin` must pass with no new warnings.

---

### 3.2 MediaPublisher.kt — Review @Suppress("DEPRECATION")
**File:** `app/src/main/java/io/github/ricker72/clipvault/media/MediaPublisher.kt`
**Line:** 72
**Action:** Investigate if deprecated API can be replaced with modern equivalent. If not, keep suppression with comment.

---

## Phase 4: Shared Utility Extraction (Safe, No Behavior Change)

### 4.1 Extract localVideoFile to shared utility
**File:** `app/src/main/java/io/github/ricker72/clipvault/ui/downloads/DownloadsScreen.kt`
**Lines:** 242-258
**Changes:** Move `localVideoFile` to `DownloadActions.kt` as `internal fun localVideoFile(context: Context, record: DownloadRecord): File?`
**Rationale:** Used in `DownloadsScreen` for compression; may be needed elsewhere. Currently private to composable.

**Signatures:** 
- New: `internal fun localVideoFile(context: Context, record: DownloadRecord): File?` in `DownloadActions.kt`
- Update `DownloadsScreen.kt` to use the shared function

---

### 4.2 Extract extractSharedUrl to shared utility
**File:** `app/src/main/java/io/github/ricker72/clipvault/MainActivity.kt`
**Lines:** 200-204
**Changes:** Move `extractSharedUrl` to `ShareLinks.kt` (already exists for `extractShareLink`) as `internal fun extractSharedUrl(intent: Intent): String?`
**Rationale:** Centralize intent URL extraction logic.

**Signatures:**
- New: `internal fun extractSharedUrl(intent: Intent): String?` in `ShareLinks.kt`
- Update `MainActivity.kt` to use shared function

---

## Phase 5: Code Style & Modernization (Safe, No Behavior Change)

### 5.1 Replace deprecated PackageManager.versionName extension
**File:** `app/src/main/java/io/github/ricker72/clipvault/MainActivity.kt`
**Lines:** 432-434
**Change:** Use `PackageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0)).versionName` (API 33+) with compat fallback.

**Signatures:** No signature changes; internal implementation only.

---

### 5.2 VideoPlayerViewModelFactory — Improve unchecked cast
**File:** `app/src/main/java/io/github/ricker72/clipvault/ui/player/VideoPlayerScreen.kt`
**Lines:** 385-393
**Change:** Use `ViewModelProvider.Factory.create` with proper generics or `@Suppress("UNCHECKED_CAST")` with explanatory comment.

**Signatures:** No signature changes.

---

## Verification Gates (All Phases)

```powershell
# After each phase
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
```

**Device smoke test (after all phases):**
```powershell
$adb = "C:\Users\samatha\AppData\Local\Android\Sdk\platform-tools\adb.exe"
& $adb install -r app\build\outputs\apk\debug\app-debug.apk
& $adb shell am force-stop io.github.ricker72.clipvault
& $adb shell am start -n io.github.ricker72.clipvault/.MainActivity
Start-Sleep -Seconds 5
& $adb logcat -d -s ClipVault AndroidRuntime:E | Select-Object -Last 80
```

**Manual checks:**
1. App opens on Home; no crash dialog
2. Bottom bar shows Home, Downloads, Library, Settings
3. Share flow: share a TikTok/YouTube link → resolves or shows clear error
4. Direct download section: paste URL → download → appears in list
5. Library: category filter, search, Open, Share, Remove work
6. Compression: compress a video → progress moves → success

---

## Out of Scope (Explicitly NOT in this campaign)

- Any changes to FacebookUrlNormalizer, TikTokUrlNormalizer
- Any changes to yt-dlp per-platform branches in YtDlpMediaResolver
- Any changes to ACTION_VIEW intent filters in AndroidManifest.xml
- Any changes to requiresCookies flag or FacebookVideoExtractor.requiresCookies
- Any changes to resolver chain order in ResolverChain/PlatformResolverRegistry
- Any changes to yt-dlp wrapper, youtubedl-android usage, OkHttp config
- New features (subtitle support, etc.) — those are separate plans
- Behavioral changes to download logic, media resolution, or share flow

---

## Risk Mitigation

| Risk | Mitigation |
|------|------------|
| String resource missing in Spanish | Add both English and Spanish in same CL; verify with `./gradlew :app:assembleDebug` |
| Shared utility breaks callers | Keep function signatures identical; only move location |
| Double VaultLockController removal breaks state | VaultLockController is stateless (holds only MutableStateFlow); single instance is correct |
| Deprecated API replacement fails | Only replace if direct modern equivalent exists; otherwise keep @Suppress with comment |

---

## Definition of Done

- [ ] All 5 phases completed
- [ ] `:app:compileDebugKotlin`, `:app:testDebugUnitTest`, `:app:assembleDebug` exit `0`
- [ ] No new lint warnings
- [ ] Device smoke test passes
- [ ] No runtime behavior changes verified manually
- [ ] Run log written with evidence