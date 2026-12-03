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

> **ClipVault** resolves a link you paste and lets you choose which file to save. It requires no account, shows no advertising, and uploads nothing to its own servers. It keeps up to 100 previous downloads on your device (title, author, thumbnail and file; never the original link), and you can clear the history anytime from Downloads.

- 🎬 **Animated intro** with gradient, particles, logo and animated title, with **Skip** button.
- 🧭 **Platform selector** with its own visual identity per platform.
- 🔗 **Automatic link paste** from clipboard and validation before resolving.
- 🖼️ **Real preview:** looping clip for MP4, concrete image for carousels and cover art from the original video for MP3.
- ⬇️ **Formats per platform:** MP4, HD images and audio, with quality selector for YouTube and TikTok.
- 🎚️ **YouTube HD local:** when the video offers it, you can choose 1080p, 720p or 480p; the app downloads video and audio separately and merges them on the device.
- 🔁 **Own method first:** for TikTok and Facebook, the app reads the platform's public page first and extracts the MP4, images or audio it exposes. If it fails, it may use an external service (ssstik.io for TikTok, fdownloader.net for Facebook) only if you authorize it; then the link travels to that third-party service.
- 📊 **Live tracking:** progress, size, status — including **paused** and "Merging audio and video…" — plus open or cancel actions.
- 📂 **Organized output:** everything goes to `Descargas/clipvault/` on your device.
- 📱 **Edge-to-Edge:** respects `WindowInsets.safeDrawing` for status bar and navigation bar.
- 🎨 **`Rounded` iconography** throughout the UI and vector launcher icon centered in the safe area.
- ✅ **Verified quality:** 173 JVM tests, 74 instrumented tests on device, lint with no errors, installable release APK.

## 🎬 Usage flow

```text
Animated intro → Platform selector → Paste link
       → Preview → Choose format → Download and tracking
```

<details>
<summary><font color="#25F4EE">🔎 View flow details</font></summary>

1. The intro is shown when you open the app and can be skipped.
2. The selector chooses the platform; the theme color changes with it.
3. The app validates the link: requires HTTPS, rejects embedded credentials and checks the domain.
4. The content is resolved and a preview matching the chosen format is shown.
5. `DownloadManager` enqueues the file and the screen polls its progress until it completes, pauses or cancels.
6. If the own method for TikTok or Facebook fails, the app may use the external service (ssstik.io / fdownloader.net) only with your authorization; you can remember the decision or change it in **Settings › Downloads**.

</details>

## ✅ Version 2.3 status

| Verification | Result |
|---|---|
| JVM tests | **173 tests · 0 failures** |
| Instrumented tests | **74 tests on device · 0 failures** |
| Android Lint | **0 errors** (42 pre-existing icon warnings) |
| Release APK | `clipvault.apk` generated, signed and installable |
| Own method | TikTok (MP4/images/audio) and Facebook (HD/SD/cover) |

## 🧩 Supported platforms

| Platform | Identity | Available formats |
|---|---|---|
| 📱 TikTok | <font color="#FE2C55">● Pink</font> | MP4 · HD images · MP3 · Audio preview |
| 📺 YouTube | <font color="#FF0000">● Red</font> | MP4 360p/480p/720p/1080p* · Audio M4A (labeled MP3) |
| 👍 Facebook | <font color="#1877F2">● Blue</font> | MP4 · HD · Best qualities first |

\* HD qualities depend on what the video offers publicly. If a quality is unavailable or cannot be validated safely, it is not shown.

> For TikTok and Facebook, the app tries its **own method** first, reading the public page. If it fails, it asks whether you want to try the **external service** (ssstik.io for TikTok, fdownloader.net for Facebook); you can remember the decision or change it in **Settings › Downloads**. Both methods only read public content and do not sign in or bypass verification.

> The download flow is shared: resolution and theme change, not how you use the app.

> On YouTube, HD qualities are downloaded as **video MP4/AVC + audio MP4/AAC** and merged locally with `MediaMuxer`/`MediaExtractor`, without re-encoding. The standalone audio file is saved as `.m4a`; the interface labels it «MP3» for familiarity.

## 🏗️ Code architecture

Built with **Kotlin**, **Jetpack Compose**, **Material 3** and **Coil**. No heavy navigation frameworks: navigation is a `when` over a sealed `Screen`.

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

- **Single source of truth for URLs:** `AllowedHosts` validates scheme, credentials and host before every network hop.
- **POST without forwarding:** the request body is not propagated to a redirect.
- **YouTube without WebView:** Kotlin queries the player directly with the public Android profile; no cookies, API keys or tokens.
- **HD local, no server:** adaptive qualities are downloaded with per-host validation, merged with `MediaMuxer` and published to `Descargas/clipvault/`.
- **Own method first, external service with consent:** for TikTok and Facebook the app tries its own method first; if it fails, the external service (ssstik.io / fdownloader.net) is only used after your authorization. Policy `ASK` shows a dialog; `ALLOW` and `DENY` are saved in Settings.
- **Public content:** the own method reads the public page and discards any URL outside the platform allowlist. It uses no accounts, session cookies and does not attempt to solve captchas.
- **Verification respected:** if the service asks for a captcha or challenge, the app fails with a clean message instead of trying to bypass it.
- **Explicit states:** the UI distinguishes download, pause, error and post-process muxing.
- **On-demand notifications:** requested only when you start a download, not when opening the app.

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

The full policy is in [PRIVACY_POLICY.md](PRIVACY_POLICY.md) and also inside the app, via the privacy icon in the header.

**Third-party services:** for TikTok and Facebook, if the own method fails and you authorize it, the app contacts an external service — **ssstik.io for TikTok** and **fdownloader.net for Facebook** — which are third-party services not controlled by this app, with their own privacy policies and possible tracking. The link you paste travels to that service only when you authorize it; the app itself does not store the link.

## ⚠️ Known limitations

- **Video availability:** not all videos expose 1080p/720p/480p or MP4/AVC-compatible tracks.
- **Own method:** works with public content the platform exposes on its page; does not access private, signed-in or verification-protected content.
- **Formats/encryption:** formats incompatible with MP4/Muxer and URLs that cannot be validated safely are rejected.
- **YouTube may be intermittent:** the player is queried with the public Android Innertube client, which YouTube rotates periodically. When a rotation takes effect, many videos return ciphered formats or require a PO token; the app then stops with a clean "encrypted" message and never tries to bypass it. Resolution may fail for a period until the client profile is updated.
- **Performance:** HD download may take longer than 360p because it downloads two tracks and merges them locally; throughput depends on the CDN and the device network.
- **Storage:** on Android 7–9 the legacy storage permission is used to write to `Descargas/clipvault/`.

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

- **Android CI** (`push`/`pull request` to `main` and manual run): unit tests, lint, instrumented test compilation and release APK. The APK is published as the `clipvault-apk` artifact.
- **Android instrumented tests** (manual run): runs `connectedDebugAndroidTest` on an API 35 emulator and publishes results as an artifact.

Workflows are in `.github/workflows/`. You can reproduce the main validation locally with the build command above.

### Release signing

For a durable release you can sign with your own keystore instead of `debug.keystore` (needed to publish updates without requiring users to uninstall):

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

Place both files next to `app/build.gradle.kts`. The release build then uses your keystore; `debug` builds keep using `debug.keystore`. Publish the APK plus its SHA-256 hash in a GitHub Release (the project's real distribution channel, since Google Play excludes YouTube downloaders per policy; see F-Droid or GitHub Releases + Obtainium).

## 🎨 Color palette

| Use | Swatch | Hex |
|---|---|---|
| Primary | <font color="#FE2C55">████████</font> | `#FE2C55` |
| Cool accent | <font color="#25F4EE">████████</font> | `#25F4EE` |
| Intro and formats | <font color="#7B2FF7">████████</font> | `#7B2FF7` |
| Background | <font color="#000000">████████</font> | `#000000` |
| Surfaces | <font color="#121212">████████</font> | `#121212` |

> Swatches use `<font color>`; if a Markdown client sanitizes them, the same colors are baked into the animated banner and badges.

## 👤 Creator

> **Created and maintained by** <font color="#FE2C55">Reymundo @Ricker</font><br>
> **GitHub:** [github.com/ricker72](https://github.com/ricker72)<br>
> **License:** [MIT](LICENSE)

## 📄 License

Distributed under the [MIT](LICENSE) license. Use responsibly and respect the copyright of the content you download.

---

<p align="center"><font color="#7B2FF7">Project created by @Ricker for the community and without profit motive.</font></p>
