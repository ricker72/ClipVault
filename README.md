<div align="center">

![ClipVault — animated banner](docs/assets/banner.gif)

<h1><font color="#FE2C55">ClipVault</font></h1>

<p><font color="#25F4EE"><strong>Videos, images and audio in one place · saved to your device</strong></font></p>

![Kotlin](https://img.shields.io/badge/Kotlin-JetBrains-7F52FF?logo=kotlin&logoColor=white&style=flat-square)
![Jetpack Compose](https://img.shields.io/badge/Compose-Material%203-4285F4?logo=android&logoColor=white&style=flat-square)
![Android](https://img.shields.io/badge/Android-24%2B-3DDC84?logo=android&logoColor=white&style=flat-square)
![Version](https://img.shields.io/badge/Version-2.4-FE2C55?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-25F4EE?style=flat-square)
![Analytics](https://img.shields.io/badge/Analytics-None-2E7D32?style=flat-square)
[![Android CI](https://github.com/ricker72/ClipVault/actions/workflows/android-ci.yml/badge.svg)](https://github.com/ricker72/ClipVault/actions/workflows/android-ci.yml)
![Traffic](https://img.shields.io/badge/Traffic-HTTPS%20only-1E88E5?style=flat-square)
![Platforms](https://img.shields.io/badge/Platforms-3-7B2FF7?style=flat-square)
![Audio](https://img.shields.io/badge/Preview-with%20audio-7B2FF7?style=flat-square)
![Quality](https://img.shields.io/badge/Quality-HD%20first-FE2C55?style=flat-square)
![Non-profit](https://img.shields.io/badge/Community-Non-profit-2E7D32?style=flat-square)
![Compression](https://img.shields.io/badge/Compression-Real%20FFmpeg-FE2C55?style=flat-square)

**Package:** `io.github.ricker72.clipvault` · **Min SDK:** 24 · **Target SDK:** 35

</div>

---

## ✨ What it does

> **ClipVault** is a privacy-first Android downloader for TikTok, YouTube and Facebook. Paste a link, preview the content and save the file you want — no account, no ads, no tracking and nothing uploaded to any server of its own.

It keeps up to 100 previous downloads on your device (title, author, thumbnail and file path — never the original link). You can clear the history at any time from the Downloads screen.

- 🎬 **Animated intro** with gradient, particles, logo and animated title (skippable)
- 🧭 **Platform selector** with a unique visual identity per platform
- 🔗 **Automatic clipboard paste** and strict link validation before resolving
- 🖼️ **Real preview** — looping clip for MP4, image for carousels, cover art for audio
- ⬇️ **Multiple formats** — MP4, HD images and audio, with quality selector for YouTube and TikTok
- 🎚️ **YouTube HD on-device** — downloads video + audio separately and merges them locally (no re-encoding)
- 🔁 **Own method first** — for TikTok and Facebook the app reads the public page; only falls back to an external service if you explicitly authorize it
- 📊 **Live progress** — size, status (including paused and “Merging audio and video…”), open or cancel
- 📂 **Organized output** — everything is saved under `Descargas/clipvault/`
- 🗜️ **Real video compression** — H.264/CRF compression from the Downloads screen with real FFmpeg progress, cancel, atomic output, AAC audio fallback, replace-original with backup, and Share/Open of the result
- 📥 **Direct ClipVault downloads** — collapsible direct-download section on the Downloads tab that registers each result in the history and Library
- 📱 **Edge-to-edge** — respects system bars via `WindowInsets.safeDrawing`
- ✅ **Verified** — clean compile, JVM unit tests, zero lint errors, signed release APK, device smoke matrix on a physical device

## 📥 Get the app

Download the latest release APK from the [Releases](https://github.com/ricker72/ClipVault/releases) page.

> Google Play does not allow YouTube downloaders. The official distribution channels are **GitHub Releases** and, optionally, Obtainium or F-Droid.

## 🎬 Usage flow

```text
Animated intro → Platform selector → Paste link
        → Preview → Choose format → Download and tracking
```

<details>
<summary><font color="#25F4EE">🔎 View flow details</font></summary>

1. The intro is shown when you open the app and can be skipped.
2. Choose the platform; the theme color changes accordingly.
3. The app validates the link (HTTPS required, no embedded credentials, domain allowlist).
4. Content is resolved and a matching preview is shown.
5. `DownloadManager` enqueues the file and the UI tracks progress until completion, pause or cancel.
6. For TikTok / Facebook, if the own method fails the app asks permission before contacting an external service (ssstik.io / fdownloader.net). You can remember the decision in **Settings › Downloads**.
7. From **Downloads** you can open, share or compress any finished video. Compression runs real FFmpeg with live progress and can replace the original file safely (keeps a `.orig-backup` until the new file is in place).
8. The **Direct ClipVault downloads** section (collapsible on the Downloads tab) lets you paste a URL, download it with yt-dlp, and have it appear in Downloads and Library.

</details>

## ✅ Version 2.4 status

| Verification | Result |
|---|---|
| Clean compile | **BUILD SUCCESSFUL** (from a clean Gradle invocation) |
| JVM unit tests | **190 tests · 0 failures** (35 suites) |
| Android Lint | **0 errors** |
| Release APK | `clipvault.apk` generated (debug-signed locally) |
| Instrumented tests | Run on a physical device (`V49HZHRWQG6LFUKF`, Android 13 / API 33) |
| Compression device test | **2/2 passing** (compress generated video, replace-original) |
| Own method | TikTok (MP4 / images / audio) and Facebook (HD / SD / cover) |

## 🧩 Supported platforms

| Platform | Identity | Available formats |
|---|---|---|
| 📱 TikTok | <font color="#FE2C55">● Pink</font> | MP4 · HD images · MP3 · Audio preview |
| 📺 YouTube | <font color="#FF0000">● Red</font> | MP4 360p / 480p / 720p / 1080p* · Audio M4A (labeled MP3) |
| 👍 Facebook | <font color="#1877F2">● Blue</font> | MP4 · HD · Best qualities first |

\* HD qualities depend on what the video exposes publicly. Unavailable or unsafe qualities are simply not shown.

> For TikTok and Facebook the app tries its **own method** first (public page). If it fails it asks whether you want to try the **external service** (ssstik.io / fdownloader.net). Both methods only read public content and never sign in or bypass verification.

> On YouTube, HD qualities are downloaded as **video MP4/AVC + audio MP4/AAC** and merged locally with `MediaMuxer` / `MediaExtractor` (no re-encoding). Standalone audio is saved as `.m4a` and labeled “MP3” in the UI for familiarity.

## 🏗️ Code architecture

Built with **Kotlin**, **Jetpack Compose**, **Material 3** and **Coil**. Navigation is a simple `when` over a sealed `Screen` — no heavy navigation libraries.

<details>
<summary><font color="#7B2FF7">📁 View layer map</font></summary>

```text
app/src/main/java/io/github/ricker72/clipvault/
├── MainActivity.kt          # Edge-to-Edge, permissions, tab navigation
├── App.kt                   # Application, Configuration.Provider (WorkManager once)
├── data/
│   ├── AllowedHosts.kt      # Allowlist: HTTPS, host and credentials
│   ├── AppSettings.kt       # Persisted user preferences
│   ├── CompressionResult.kt # Compression outcome + audio-fallback flag
│   ├── DownloadFormat.kt    # VIDEO / IMAGE / AUDIO enum
│   ├── DownloadLabelSpec.kt # Visible label specification
│   ├── DownloadMedia.kt     # Resolved media + qualities
│   ├── DownloadPreview.kt   # Cover per format
│   ├── DownloadRecord.kt    # Persistent download history record
│   ├── DownloadRegistry.kt  # In-memory + SharedPreferences history
│   ├── DownloadSnapshot.kt  # Terminal download state
│   ├── DownloadSource.kt    # System / Hd download identity
│   ├── ExternalFallbackPolicy.kt  # ASK / ALLOW / DENY
│   ├── Platform.kt          # Domains, links and video IDs
│   ├── PlatformResolverRegistry.kt # Resolver chain registry
│   ├── QuickEnqueueUseCase.kt # Enqueue from share sheet / direct section
│   ├── ResolveEngine.kt     # OWN / NEWPIPE / YTDLP / EXTERNAL
│   ├── ResolveOutcome.kt    # Success / FallbackAvailable / Failed
│   ├── ResolverChain.kt     # Own → yt-dlp → external chain
│   ├── SettingsRepository.kt# Settings store access
│   ├── SettingsStore.kt     # SharedPreferences persistence
│   ├── YtDlpUpdater.kt      # yt-dlp binary self-update
│   ├── YtDlpMediaResolver.kt# yt-dlp resolver (+ YtDlpFormat)
│   └── NewPipeMediaResolver.kt# NewPipe YouTube resolver (GPL-gated, off by default)
├── service/
│   ├── ResolverSyncWorker.kt# Periodic yt-dlp update worker
│   └── HdDownloadService.kt # Foreground service for HD downloads
├── ui/
│   ├── HomeScreen.kt        # Link input, resolve, preview, enqueue
│   ├── share/
│   │   ├── ShareReceiverActivity.kt   # System share target
│   │   ├── ShareDownloadViewModel.kt  # Resolve + enqueue from share
│   │   ├── QuickDownloadSheet.kt      # Qualities / audio sheet
│   │   └── ShareLinks.kt              # Link extraction
│   ├── compress/
│   │   ├── VideoCompressionViewModel.kt
│   │   ├── CompressVideoSheet.kt
│   │   └── CompressionActions.kt      # Share / Open via FileProvider
│   ├── downloads/
│   │   ├── DownloadsScreen.kt         # History + compress + direct section
│   │   ├── ClipVaultDownloadViewModel.kt
│   │   ├── ClipVaultDownloadSection.kt
│   │   ├── DownloadCard.kt / DownloadItemCard.kt
│   │   └── DownloadUiState.kt
│   ├── library/
│   │   ├── MediaLibraryScreen.kt
│   │   ├── MediaLibraryViewModel.kt
│   │   └── LibraryActions.kt          # content:// Share with cache fallback
│   ├── settings/SettingsScreen.kt
│   ├── components/…               # Reusable Compose widgets
│   ├── FallbackConsentDialog.kt   # Authorization before external service
│   ├── PrivacyDialog.kt
│   └── theme/                     # Color.kt and Theme.kt
├── data/ (FFmpeg)
│   ├── FfmpegCommandBuilder.kt    # -progress pipe:1 / AAC fallback args
│   ├── FfmpegProgress.kt          # out_time progress parser
│   └── VideoCompressor.kt         # Real FFmpeg runner, atomic publish, cancel
└── data/ (FFmpeg)
    └── …

app/src/test/          # JVM tests (JUnit + MockWebServer)
app/src/androidTest/   # Instrumented tests on a physical device
docs/goals/            # Goal plans A–D and run logs
docs/assets/           # banner.gif and privacy.gif
```

</details>

### Design decisions

- **Single source of truth for URLs** — `AllowedHosts` validates scheme, credentials and host before every network hop.
- **POST without forwarding** — the request body is never propagated on a redirect.
- **YouTube without WebView** — Kotlin queries the player directly with the public Android profile; no cookies, API keys or tokens.
- **HD local, no server** — adaptive qualities are downloaded with per-host validation, merged with `MediaMuxer` and published to `Descargas/clipvault/`.
- **Own method first, external service with consent** — for TikTok and Facebook the app tries its own method first; the external service is used only after explicit authorization (`ASK` / `ALLOW` / `DENY` in Settings).
- **Public content only** — the own method reads the public page and discards any URL outside the platform allowlist. No accounts, no session cookies, no captcha solving.
- **Verification respected** — if a service asks for a captcha or challenge the app fails cleanly instead of trying to bypass it.
- **Explicit states** — the UI clearly distinguishes download, pause, error and post-process muxing.
- **On-demand notifications** — requested only when a download starts, not when the app opens.
- **WorkManager once** — `App` implements `Configuration.Provider`; subsystems start with independent `runCatching` so one failure never hides another.
- **Atomic compression output** — FFmpeg writes to a temp file in the destination directory; `replaceOriginal` swaps via `.orig-backup` and only deletes the backup after the new file is in place.

## 🔐 Security and privacy

| Control | State |
|---|---|
| No account, analytics, advertising or trackers | <font color="#2E7D32">**Active**</font> |
| HTTPS required · cleartext blocked | <font color="#2E7D32">**Active**</font> |
| Allowed hosts and rejected credentials | <font color="#2E7D32">**Active**</font> |
| Validated redirects · POST without body on redirect | <font color="#2E7D32">**Active**</font> |
| Host-validated HD downloads (200/206) and local mux | <font color="#2E7D32">**Active**</font> |
| YouTube without WebView, cookies or tokens · verification not bypassed | <font color="#2E7D32">**Active**</font> |
| External service only with consent · public content only | <font color="#2E7D32">**Active**</font> |
| No logs with links · backup disabled | <font color="#2E7D32">**Active**</font> |
| WorkManager initialized exactly once | <font color="#2E7D32">**Active**</font> |
| Compression temp files never exposed to other apps | <font color="#2E7D32">**Active**</font> |

<details>
<summary><font color="#2E7D32">🛡️ View applied controls</font></summary>

- `network_security_config.xml` + `usesCleartextTraffic="false"`.
- `allowBackup="false"` and `fullBackupContent="false"`.
- Permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS` (on demand), `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` for HD downloads, and `WRITE_EXTERNAL_STORAGE` only up to API 28.
- YouTube is resolved with a direct HTTPS `POST` from Kotlin; the request only carries the client context and the validated video ID.
- HD downloads use GET validated against the allowlist, accept `200/206`, and do not follow redirects to non-allowed hosts.
- If YouTube returns `LOGIN_REQUIRED` or another verification, a clear error is shown; the app does not try to circumvent it.
- Share/Open use `FileProvider` content URIs (`${applicationId}.fileprovider`) — never raw `file://` — with temporary read permission.

</details>

The full policy is in [PRIVACY_POLICY.md](PRIVACY_POLICY.md) and also inside the app (privacy icon in the header).

**Third-party services:** for TikTok and Facebook, if the own method fails and you authorize it, the app contacts **ssstik.io** (TikTok) or **fdownloader.net** (Facebook). These are third-party services with their own privacy policies. The link travels to that service only when you authorize it; the app itself never stores the original link.

## ⚠️ Known limitations

- **Video availability** — not every video exposes 1080p/720p/480p or MP4/AVC-compatible tracks.
- **Own method** — works only with public content the platform exposes on its page; private, signed-in or verification-protected content is out of scope.
- **Formats / encryption** — formats incompatible with MP4/Muxer and URLs that cannot be validated safely are rejected.
- **YouTube may be intermittent** — the public Android Innertube client is rotated periodically by YouTube. When a rotation takes effect many videos return ciphered formats or require a PO token; the app then stops with a clean “encrypted” message and never tries to bypass it.
- **Performance** — HD download takes longer than 360p because two tracks are downloaded and merged locally. Compression of long videos can take tens of seconds; progress is real and cancel kills the FFmpeg process.
- **Storage** — on Android 7–9 the legacy storage permission is used to write to `Descargas/clipvault/`.
- **Release signing** — the local release build is signed with `debug.keystore` unless you provide `release-signing.properties`.

## 🛠️ Build

**Requirements:** Android Studio Ladybug (2024.2.1) or later · JDK 17 · Android SDK 35.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
.\gradlew.bat clean :app:testDebugUnitTest :app:lintDebug :app:assembleDebugAndroidTest assembleRelease --no-daemon --console=plain
```

Resulting APK:

```text
app\build\outputs\apk\release\clipvault.apk
```

```powershell
adb install -r app\build\outputs\apk\release\clipvault.apk
```

> By default the release variant is signed with the local `debug.keystore`, so this command updates a previous installation without uninstalling. Requires USB debugging enabled and the device authorized in `adb devices`.

## 🔁 Continuous integration

- **Android CI** (`push` / `pull request` to `main` and manual run): unit tests, lint, instrumented test compilation and release APK. The APK is published as the `clipvault-apk` artifact.
- **Android instrumented tests** (manual run): runs `connectedDebugAndroidTest` on a physical device and publishes results as an artifact.

Workflows live in `.github/workflows/`. You can reproduce the main validation locally with the build command above.

### Release signing

For a durable release you can sign with your own keystore instead of `debug.keystore` (needed to publish updates without forcing users to uninstall):

```powershell
keytool -genkeypair -v -keystore release-keystore.jks ^
  -alias clipvault-release -keyalg RSA -keysize 2048 -validity 10000
```

Create `release-signing.properties` (gitignored, never commit it):

```text
storeFile=release-keystore.jks
storePassword=...
keyAlias=clipvault-release
keyPassword=...
```

Place both files next to `app/build.gradle.kts`. The release build then uses your keystore; `debug` builds keep using `debug.keystore`. Publish the APK plus its SHA-256 hash in a GitHub Release (the project’s real distribution channel, since Google Play excludes YouTube downloaders).

## 🎨 Color palette

| Use | Swatch | Hex |
|---|---|---|
| Primary | <font color="#FE2C55">████████</font> | `#FE2C55` |
| Cool accent | <font color="#25F4EE">████████</font> | `#25F4EE` |
| Intro and formats | <font color="#7B2FF7">████████</font> | `#7B2FF7` |
| Background | <font color="#000000">████████</font> | `#000000` |
| Surfaces | <font color="#121212">████████</font> | `#121212` |

## 👤 Creator

> **Created and maintained by** <font color="#FE2C55">Reymundo @Ricker</font><br>
> **GitHub:** [github.com/ricker72](https://github.com/ricker72)<br>
> **License:** [MIT](LICENSE)

## 📄 License

Distributed under the [MIT](LICENSE) license. Use responsibly and respect the copyright of the content you download.

---

<p align="center"><font color="#7B2FF7">Project created by @Ricker for the community and without profit motive.</font></p>
