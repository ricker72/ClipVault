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
![Vault](https://img.shields.io/badge/Vault-Encrypted-2E7D32?style=flat-square)
![Compression](https://img.shields.io/badge/Compression-Real%20FFmpeg-FE2C55?style=flat-square)

**Package:** `io.github.ricker72.clipvault` · **Min SDK:** 24 · **Target SDK:** 35

</div>

---

## ✨ What it does

> **ClipVault** is a privacy-first Android downloader for TikTok, YouTube and Facebook. Paste a link, preview the content and save the file you want — no account, no ads, no tracking and nothing uploaded to any server of its own.

It keeps your downloads on your device. You can save to Downloads or to the private encrypted vault, and clear local history at any time.

- 🎬 **Animated intro** with gradient, particles, logo and animated title (skippable)
- 🧭 **Platform selector** with a unique visual identity per platform
- 🔗 **Automatic clipboard paste** and strict link validation before resolving
- 🖼️ **Real preview** — looping clip for MP4, image for carousels, cover art for audio
- ⬇️ **Multiple formats** — MP4, HD images and audio, with quality selector for YouTube and TikTok
- 🎚️ **YouTube HD on-device** — downloads video + audio separately and merges them locally (no re-encoding)
- 🔐 **Private encrypted vault** — saves media into app-private encrypted storage
- 🧩 **Muxed quality support (video + audio)** — muxed/adaptive qualities can be downloaded and merged, including when saving to the private vault (trusted HTTPS download, local mux, encrypted output, temp cleanup)
- 📤 **Quick download from Share** — share a link into ClipVault and download from the quick sheet without leaving the source app
- 📥 **Direct ClipVault downloads** — collapsible direct-download section on the Downloads tab (yt-dlp) that registers results in history/library
- 📊 **Live progress** — size, status, open or cancel
- 📂 **Organized output** — files saved under `Descargas/clipvault/`
- 🗜️ **Real video compression** — H.264/CRF compression from Downloads with real FFmpeg progress, cancel, atomic output and Share/Open
- 📱 **Edge-to-edge** — respects system bars via `WindowInsets.safeDrawing`

## 📥 Get the app

Download the latest release APK from the [Releases](https://github.com/ricker72/ClipVault/releases) page.

| File | SHA-256 |
|---|---|
| `clipvault.apk` (release) | `7de6f08974a737a32141ac3c72ee743fb742245cab8cc58b8794a1dc9f43588e` |

> Google Play does not allow YouTube downloaders. The official distribution channels are **GitHub Releases** and, optionally, Obtainium or F-Droid.

## 🎬 Usage flow

```text
Animated intro → Platform selector → Paste link
        → Preview → Choose format → Download (Downloads or Private vault)
```

<details>
<summary><font color="#25F4EE">🔎 View flow details</font></summary>

1. The intro is shown when you open the app and can be skipped.
2. Choose the platform; the theme color changes accordingly.
3. The app validates the link (HTTPS required, no embedded credentials, domain allowlist).
4. Content is resolved and a matching preview is shown.
5. Choose format/quality and destination (Downloads or private vault).
6. The app uses its own resolver methods for public platform content, with yt-dlp/direct-download support where configured.
7. Muxed (separate video+audio) qualities are downloaded via the trusted path, muxed locally, then saved (or encrypted into the vault). Temporary files are kept in app-private cache and cleaned up.
8. From **Downloads** you can open, share or compress finished videos. Compression runs real FFmpeg with live progress.

</details>

## 🧩 Supported platforms

| Platform | Identity | Available formats |
|---|---|---|
| 📱 TikTok | <font color="#FE2C55">● Pink</font> | MP4 · HD images · MP3 · Audio preview |
| 📺 YouTube | <font color="#FF0000">● Red</font> | MP4 qualities (incl. muxed HD when available) · Audio M4A |
| 👍 Facebook | <font color="#1877F2">● Blue</font> | MP4 · HD · Best qualities first |

\* HD/muxed qualities depend on what the video exposes publicly. Unavailable or unsafe qualities are not shown.

> The app works with public platform content. It does not sign in, bypass verification, or solve captchas.

## 🏗️ Code architecture

Built with **Kotlin**, **Jetpack Compose**, **Material 3** and **Coil**. Navigation is a simple `when` over a sealed `Screen`.

<details>
<summary><font color="#7B2FF7">📁 View layer map</font></summary>

```text
app/src/main/java/io/github/ricker72/clipvault/
├── MainActivity.kt
├── App.kt
├── data/
│   ├── AllowedHosts.kt / HttpTrust.kt / SafeDownload.kt
│   ├── DownloadMedia.kt / DownloadRecord.kt / QuickEnqueueUseCase.kt
│   ├── PlatformResolvers.kt / YtDlpMediaResolver.kt
│   └── storage/ (PrivateDownloadCoordinator, LocalMediaStorageRepository, VaultStorage)
├── service/ (HdDownloadService, ResolverSyncWorker)
├── media/ (DashMuxer)
└── ui/
    ├── HomeScreen.kt
    ├── share/ (ShareReceiverActivity, ShareDownloadViewModel, QuickDownloadSheet)
    ├── downloads/ (DownloadsScreen, ClipVaultDownload*, DownloadActions)
    ├── library/ (MediaLibraryScreen, LibraryActions)
    ├── compress/ (VideoCompressor/FFmpeg UI)
    └── settings/Privacy/Theme
```

</details>

## 🔐 Security and privacy

| Control | State |
|---|---|
| No account, analytics, advertising or trackers | <font color="#2E7D32">**Active**</font> |
| HTTPS required · cleartext blocked | <font color="#2E7D32">**Active**</font> |
| Allowed hosts and rejected credentials | <font color="#2E7D32">**Active**</font> |
| Validated redirects · trusted download path | <font color="#2E7D32">**Active**</font> |
| Private vault encrypted in app-private storage | <font color="#2E7D32">**Active**</font> |
| Mux temp files in app-private cache, cleaned up | <font color="#2E7D32">**Active**</font> |
| No logs with links · backup disabled | <font color="#2E7D32">**Active**</font> |

<details>
<summary><font color="#2E7D32">🛡️ View applied controls</font></summary>

- `network_security_config.xml` + `usesCleartextTraffic="false"`.
- `allowBackup="false"` and `fullBackupContent="false"`.
- URL/host validation before network hops; trusted download path for private/mux flows.
- Private vault files are encrypted and stored in app-private storage; mux staging uses app-private cache and is removed after completion/failure.
- Share/Open use `FileProvider` content URIs (`${applicationId}.fileprovider`) — never raw `file://`.

</details>

The full policy is in [PRIVACY_POLICY.md](PRIVACY_POLICY.md) and also inside the app.

## ⚠️ Known limitations

- **Video availability** — not every video exposes every quality or muxable tracks.
- **Public content only** — private, signed-in or verification-protected content is out of scope.
- **YouTube may be intermittent** — public client behavior can change; the app fails cleanly instead of bypassing protections.
- **Performance** — HD/mux downloads take longer because tracks are downloaded and merged locally.
- **Release signing** — release builds require `release-signing.properties` and the production keystore.

## 🛠️ Build

**Requirements:** Android Studio Ladybug (2024.2.1) or later · JDK 17 · Android SDK 35.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
.\gradlew.bat :app:compileDebugKotlin :app:testDebugUnitTest :app:assembleDebug --no-daemon --console=plain
```

Release APK (requires production signing):

```text
app\build\outputs\apk\release\clipvault.apk
```

## 🔁 Continuous integration

- **Android CI** (`.github/workflows/android-ci.yml`): validation on push/PR/manual.
- **Android instrumented tests** (`android-instrumented.yml`): manual/device workflow.
- **Android release** (`android-release.yml`): production release flow (secrets required).
- **Smoke test** (`smoke-test.yml`): smoke workflow.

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

