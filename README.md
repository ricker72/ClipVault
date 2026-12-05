<div align="center">

![ClipVault — animated banner](docs/assets/banner.gif)

<h1><font color="#FE2C55">ClipVault</font></h1>

<p><font color="#25F4EE"><strong>Videos, images and audio in one place · saved to your device</strong></font></p>

![Kotlin](https://img.shields.io/badge/Kotlin-JetBrains-7F52FF?logo=kotlin&logoColor=white&style=flat-square)
![Jetpack Compose](https://img.shields.io/badge/Compose-Material%203-4285F4?logo=android&logoColor=white&style=flat-square)
![Android](https://img.shields.io/badge/Android-24%2B-3DDC84?logo=android&logoColor=white&style=flat-square)
![Version](https://img.shields.io/badge/Version-2.3-FE2C55?style=flat-square)
![License](https://img.shields.io/badge/License-MIT-25F4EE?style=flat-square)
![Analytics](https://img.shields.io/badge/Analytics-None-2E7D32?style=flat-square)
[![Android CI](https://github.com/ricker72/ClipVault/actions/workflows/android-ci.yml/badge.svg)](https://github.com/ricker72/ClipVault/actions/workflows/android-ci.yml)
![Traffic](https://img.shields.io/badge/Traffic-HTTPS%20only-1E88E5?style=flat-square)
![Platforms](https://img.shields.io/badge/Platforms-3-7B2FF7?style=flat-square)
![Audio](https://img.shields.io/badge/Preview-with%20audio-7B2FF7?style=flat-square)
![Quality](https://img.shields.io/badge/Quality-HD%20first-FE2C55?style=flat-square)
![Non-profit](https://img.shields.io/badge/Community-Non-profit-2E7D32?style=flat-square)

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
- 📱 **Edge-to-edge** — respects system bars via `WindowInsets.safeDrawing`
- ✅ **High quality** — 196 JVM tests, 74 instrumented tests, zero lint errors, signed release APK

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

</details>

## ✅ Version 2.3 status

| Verification | Result |
|---|---|
| JVM tests | **196 tests · 0 failures** |
| Instrumented tests | **74 tests on device · 0 failures** |
| Android Lint | **0 errors** (42 pre-existing icon warnings) |
| Release APK | `clipvault.apk` generated, signed and installable |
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
├── MainActivity.kt                 # Edge-to-Edge, permissions and navigation
├── data/
│   ├── AllowedHosts.kt             # Allowlist: HTTPS, host and credentials
│   ├── SafeHttp.kt                 # Connections, POST and 200/206-validated downloads
│   ├── SafeDownload.kt             # Download to file with progress and cancellation
│   ├── ServiceUrls.kt              # Hosts and routes obfuscated
│   ├── JsonSupport.kt              # Minimal JSON parsing without dependencies
│   ├── SignedRequestValidation.kt  # Sanitized headers and verification errors
│   ├── Platform.kt                 # Domains, links and video IDs
│   ├── PlatformResolvers.kt        # Registry and own-method → external-service chain
│   ├── FacebookResolver.kt         # Facebook external service
│   ├── TikTokNativeResolver.kt     # Own TikTok method (public page)
│   ├── FacebookNativeResolver.kt   # Own Facebook method (public page)
│   ├── TrustedPageClient.kt        # GET of public pages with allowlist
│   ├── YouTubeInnertubeClient.kt   # POST directly to YouTube player
│   ├── YouTubeResolver.kt          # HD qualities, validation and progressive fallback
│   ├── DownloadLauncher.kt         # Enqueue in DownloadManager
│   ├── DownloadPaths.kt            # Descargas/clipvault/ path
│   ├── DownloadMedia.kt / VideoQuality.kt
│   ├── DownloadPreview.kt          # Cover per format
│   ├── DownloadSource.kt / DownloadStatus.kt
│   └── HdDownloadRepository.kt     # HD job state
├── media/
│   ├── DashMuxer.kt                # Merges video+audio into MP4 without re-encoding
│   └── MediaPublisher.kt           # Publishes to Descargas/clipvault/
├── service/
│   └── HdDownloadService.kt        # Foreground service for HD downloads
└── ui/
    ├── IntroScreen.kt
    ├── PlatformSelectorScreen.kt
    ├── DownloadHubScreen.kt        # Link, preview, qualities and formats
    ├── DownloadScreen.kt           # Progress, muxing and actions
    ├── FallbackConsentDialog.kt    # Authorization before external service
    ├── PrivacyDialog.kt
    ├── AppLogo.kt
    └── theme/                      # Color.kt and Theme.kt

app/src/test/          # JVM tests (JUnit + MockWebServer)
app/src/androidTest/   # Compose navigation, without loading external sites
tools/                 # Icon and animated asset generators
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

<details>
<summary><font color="#2E7D32">🛡️ View applied controls</font></summary>

- `network_security_config.xml` + `usesCleartextTraffic="false"`.
- `allowBackup="false"` and `fullBackupContent="false"`.
- Permissions: `INTERNET`, `ACCESS_NETWORK_STATE`, `POST_NOTIFICATIONS` (on demand), `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` for HD downloads, and `WRITE_EXTERNAL_STORAGE` only up to API 28.
- YouTube is resolved with a direct HTTPS `POST` from Kotlin; the request only carries the client context and the validated video ID.
- HD downloads use GET validated against the allowlist, accept `200/206`, and do not follow redirects to non-allowed hosts.
- If YouTube returns `LOGIN_REQUIRED` or another verification, a clear error is shown; the app does not try to circumvent it.

</details>

The full policy is in [PRIVACY_POLICY.md](PRIVACY_POLICY.md) and also inside the app (privacy icon in the header).

**Third-party services:** for TikTok and Facebook, if the own method fails and you authorize it, the app contacts **ssstik.io** (TikTok) or **fdownloader.net** (Facebook). These are third-party services with their own privacy policies. The link travels to that service only when you authorize it; the app itself never stores the original link.

## ⚠️ Known limitations

- **Video availability** — not every video exposes 1080p/720p/480p or MP4/AVC-compatible tracks.
- **Own method** — works only with public content the platform exposes on its page; private, signed-in or verification-protected content is out of scope.
- **Formats / encryption** — formats incompatible with MP4/Muxer and URLs that cannot be validated safely are rejected.
- **YouTube may be intermittent** — the public Android Innertube client is rotated periodically by YouTube. When a rotation takes effect many videos return ciphered formats or require a PO token; the app then stops with a clean “encrypted” message and never tries to bypass it.
- **Performance** — HD download takes longer than 360p because two tracks are downloaded and merged locally.
- **Storage** — on Android 7–9 the legacy storage permission is used to write to `Descargas/clipvault/`.

## 🛠️ Build

**Requirements:** Android Studio Ladybug (2024.2.1) or later · JDK 17+ · Android SDK 35.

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
- **Android instrumented tests** (manual run): runs `connectedDebugAndroidTest` on an API 35 emulator and publishes results as an artifact.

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
