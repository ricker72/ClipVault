# Dependencies and environment (verified)

All paths and versions below were verified on this machine on 2026-12-08. Re-run the preflight before every goal; if anything differs, stop and report.

## 1. Machine facts

| Item | Verified value | How it was verified |
| ---- | -------------- | ------------------- |
| Repo | `C:\Users\samatha\OneDrive\Desktop\SSSTikApp` | working directory |
| `JAVA_HOME` | `C:\Program Files\Java\jdk-17` | `$env:JAVA_HOME` |
| Build JDK | OpenJDK 17.0.12 (Temurin) | `& "$env:JAVA_HOME\bin\java.exe" -version` |
| `java` on `PATH` | OpenJDK 25.0.5.1 | `java -version` — **do not use for Gradle** |
| Android SDK | `C:\Users\samatha\AppData\Local\Android\Sdk` | `local.properties` → `sdk.dir=...` |
| SDK platforms | `android-34`, `android-34-ext8`, `android-35`, `android-36.1`, `android-22` | `Get-ChildItem $sdk\platforms` |
| Build-tools | `34.0.0`, `35.0.0`, `36.0.0`, `36.1.0`, `37.0.0` | `Get-ChildItem $sdk\build-tools` |
| `sdkmanager` | **not installed** (`cmdline-tools` is empty) | `Test-Path "$sdk\cmdline-tools\latest\bin\sdkmanager.bat"` → `False` |
| Emulator | present (`$sdk\emulator\emulator.exe`) | not used; physical device is faster |
| Gradle wrapper | `gradle-9.0.0-bin.zip` | `gradle/wrapper/gradle-wrapper.properties` |
| AGP | `8.7.2` | root `build.gradle.kts` |
| Kotlin / Compose plugin / Parcelize | `2.0.21` | root `build.gradle.kts` |
| compileSdk / targetSdk / minSdk | `35` / `35` / `24` | `app/build.gradle.kts` |
| Java/Kotlin target | `17` | `compileOptions` + `kotlinOptions` |
| ABI filters | `armeabi-v7a`, `arm64-v8a`, `x86_64` | `ndk { abiFilters }` |
| Native packaging | `useLegacyPackaging = true` + `android:extractNativeLibs="true"` | `app/build.gradle.kts`, manifest |
| Device | `V49HZHRWQG6LFUKF` — **last seen `device`; currently absent** (2026-12-08 recheck) | `adb devices` |
| Device model / OS | `2207117BPG`, Android 13 (API 33) | `getprop ro.product.model`, `ro.build.version.sdk` |
| Device ABI | `arm64-v8a` | `getprop ro.product.cpu.abi` |

**Known risk:** AGP 8.7.2 on Gradle 9.0.0 is not an officially supported pair. It configures and compiles on this machine (the failure is Kotlin source errors, not Gradle/AGP), so no downgrade is required. If a future Gradle invocation fails during configuration, the fallback is to pin the wrapper to Gradle `8.11.1` — that is a build-system change and needs approval.

## 2. Tool locations

```powershell
$env:JAVA_HOME                      # C:\Program Files\Java\jdk-17
$sdk = "C:\Users\samatha\AppData\Local\Android\Sdk"
$adb = "$sdk\platform-tools\adb.exe"
.\gradlew.bat                       # always the wrapper, never a system Gradle
```

`local.properties` is already correct:

```properties
sdk.dir=C\:\\Users\\samatha\\AppData\\Local\\Android\\Sdk
```

If an SDK package is ever missing, install it with Android Studio → **SDK Manager**, or unzip Android `commandline-tools` into `%LOCALAPPDATA%\Android\Sdk\cmdline-tools\latest` so that `sdkmanager.bat` exists. Do not guess an SDK path. The plans in this folder need nothing beyond what is already installed: `platforms;android-35` and `build-tools;35.0.0` are present, and the project has no `externalNativeBuild` (the NDK is not required).

## 3. Existing application dependencies (already resolved)

Source: `app/build.gradle.kts`.

| Coordinate | Version | Why it is needed |
| ---------- | ------- | ---------------- |
| `androidx.compose:compose-bom` | `2024.10.01` | Aligns Compose UI/Material3/Foundation |
| `androidx.compose.ui:ui`, `ui-graphics`, `ui-tooling-preview` | BOM | Compose UI |
| `androidx.compose.material3:material3` | BOM | Material 3 widgets, bottom sheet, chips |
| `androidx.compose.material:material-icons-extended` | BOM | Extra icons |
| `androidx.compose.foundation:foundation` | BOM (transitive) | `LazyColumn`, `clickable`, layouts. Plans A–C use it transitively, as the existing code already does. |
| `androidx.lifecycle:lifecycle-runtime-ktx`, `lifecycle-runtime-compose` | `2.8.7` | `collectAsStateWithLifecycle` |
| `androidx.activity:activity-compose` | `1.9.3` | `setContent`, `BackHandler` |
| `androidx.core:core-ktx` | `1.15.0` | `FileProvider`, permissions |
| `io.coil-kt:coil-compose` | `2.6.0` | Image loading (brings OkHttp 4.12 transitively) |
| `io.github.junkfood02.youtubedl-android:library` | `0.17.2` | yt-dlp runtime |
| `io.github.junkfood02.youtubedl-android:ffmpeg` | `0.17.2` | FFmpeg binaries and shared libraries |
| `io.github.junkfood02.youtubedl-android:aria2c` | `0.17.2` | download accelerator |
| `androidx.work:work-runtime-ktx` | `2.9.0` | periodic yt-dlp update worker |
| `junit:junit` | `4.13.2` | JVM tests |
| `com.squareup.okhttp3:mockwebserver` | `4.12.0` | JVM network tests |
| `androidx.test:runner` / `ext:junit` / Compose `ui-test-junit4` | `1.6.2` / `1.2.1` / BOM | instrumented tests |

Repositories are already configured in `settings.gradle.kts`: `google()`, `mavenCentral()`, `https://jitpack.io`.

## 4. New dependencies per plan

### Plan A and Plan B — none

Both plans use only what is already resolved. Plan B uses the FFmpeg binary that `io.github.junkfood02.youtubedl-android:ffmpeg:0.17.2` already ships.

### Plan C1–C4 — none

### Plan C5 (optional, **GPL gate**) — NewPipeExtractor

Do not add this until the user explicitly accepts that the app would include GPL-3.0 code. See `30-plan-c-resolvers-library.md`, section C5.

| Coordinate | Version | Source | Verified | Notes |
| ---------- | ------- | ------ | -------- | ----- |
| `com.github.teamnewpipe:NewPipeExtractor` | `v0.24.6` | `https://jitpack.io` | POM `200`, jar `648,745` bytes, Gradle module `200` | README-recommended coordinate. GPL-3.0. |
| `com.android.tools:desugar_jdk_libs_nio` | `2.1.5` | `https://dl.google.com/dl/android/maven2` | `maven-metadata.xml` release `2.1.5` | **Required** by NewPipeExtractor when `minSdk < 33`; this project is `minSdk 24`. |
| `com.squareup.okhttp3:okhttp` | `4.12.0` | `mavenCentral` | already on the classpath via Coil | Add explicitly only if C5 needs a compile-time type; otherwise omit. |

Exact Gradle changes for C5 (also requires `isCoreLibraryDesugaringEnabled = true` in `compileOptions`):

```kotlin
implementation("com.github.teamnewpipe:NewPipeExtractor:v0.24.6")
coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.5")
```

`app/proguard-rules.pro` additions (release build currently has `isMinifyEnabled = false`, but keep the rules correct):

```proguard
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.tools.**
```

Resolution check (no manual download needed):

```powershell
.\gradlew.bat :app:dependencies --configuration debugRuntimeClasspath | Select-String "NewPipeExtractor|desugar_jdk_libs_nio|jsoup|rhino"
```

JitPack availability check:

```powershell
(Invoke-WebRequest "https://jitpack.io/com/github/teamnewpipe/NewPipeExtractor/v0.24.6/NewPipeExtractor-v0.24.6.pom").StatusCode   # 200
```

### What must NOT be used

| Wrong thing | Why |
| ----------- | --- |
| `com.github.NewPipeExtractor.NewPipeExtractor:NewPipeExtractor:VERSION` (the commented line in `app/build.gradle.kts`) | Wrong group/artifact. The verified coordinate is above. |
| `com.yausername.ffmpeg.FFmpeg.execute(...)` / `.kill(...)` | These methods do not exist in `0.17.2`. `javap` shows only `init(Context)` and `getInstance()`. |
| `java` 25 from `PATH` for Gradle | AGP/Kotlin are validated against JDK 17 here; Gradle picks `JAVA_HOME`, so do not override it. |
| System `gradle` | The project pins Gradle 9.0.0 through the wrapper. |
| Emulator for final evidence | The requirement is a build/test on the connected device `V49HZHRWQG6LFUKF`. CI may additionally use the emulator. |

## 5. FFmpeg runtime (verified on the device)

`FFmpeg.init(context)` does not expose an execute API. `javap -c` of `com.yausername.ffmpeg.FFmpeg` shows it:

1. Sets `binDir = File(context.applicationInfo.nativeLibraryDir)`.
2. Unzips `libffmpeg.zip.so` into `File(context.noBackupFilesDir, "youtubedl-android/packages/ffmpeg")`.
3. The zip contains `usr/lib/*.so` (shared libraries), **not** a `usr/bin/ffmpeg`.

The executable is `nativeLibraryDir/libffmpeg.so` (ELF `ET_DYN`, interpreter `/system/bin/linker`). It must be launched with `LD_LIBRARY_PATH` pointing to the unpacked `usr/lib` directory.

Verified by pushing the AAR's arm64 payload to `/data/local/tmp` and running it on `V49HZHRWQG6LFUKF`:

```text
ffmpeg version 7.0.1 ... configuration: ... --enable-libx264 --enable-libx265 ...
libx264  H.264 / AVC ...
aac      AAC (Advanced Audio Coding)
```

Verified encode (same command shape the plans use):

```text
IN_EXIT=0   in.mp4  194,425 bytes
OUT_EXIT=0  out.mp4  71,538 bytes
-progress pipe:1 emits: out_time_ms=..., progress=end
```

Consequences for the plans:

- Plan A/B must run `ProcessBuilder` with `command = ["<nativeLibraryDir>/libffmpeg.so", ...]` and `environment()["LD_LIBRARY_PATH"] = "<noBackupFilesDir>/youtubedl-android/packages/ffmpeg/usr/lib"`.
- `-c:v libx264`, `-crf`, `-preset`, `-pix_fmt yuv420p`, `-c:a copy`, `-movflags +faststart` are supported.
- `useLegacyPackaging = true` and `android:extractNativeLibs="true"` are load-bearing: they guarantee that `libffmpeg.so` exists as an executable file in `nativeLibraryDir`. Do not change them.
- Do not call `FFmpeg.init` and assume it gives you an executor; it only prepares the files.

Device-side inspection (debug build only, after install):

```powershell
& $adb shell run-as io.github.ricker72.clipvault ls -l /data/user/0/io.github.ricker72.clipvault/no_backup/youtubedl-android/packages/ffmpeg/usr/lib
& $adb shell dumpsys package io.github.ricker72.clipvault | Select-String "nativeLibraryDir|versionName"
```

## 6. Preflight (run before every goal and paste into the run log)

```powershell
$env:JAVA_HOME
& "$env:JAVA_HOME\bin\java.exe" -version
Get-Content local.properties
& "C:\Users\samatha\AppData\Local\Android\Sdk\platform-tools\adb.exe" devices
.\gradlew.bat --version
```

Expected:

- `JAVA_HOME` = `C:\Program Files\Java\jdk-17`
- `java version "17.0.12"` (not 25)
- `sdk.dir=C\:\\Users\\samatha\\AppData\\Local\\Android\\Sdk`
- `V49HZHRWQG6LFUKF	device` (not `offline`, not `unauthorized`)
- Gradle `9.0.0`, launcher `JVM 17.0.12`

Stop and report if any line differs.

## 7. Baseline build reality

```powershell
.\gradlew.bat :app:compileDebugKotlin
```

Currently exits `1` with **93 Kotlin errors** across 5 files (`BUILD FAILED in 1m 33s`). Do not treat any "tests pass" claim in `README.md` as current evidence until plan A is green.

## 8. Reusable gate commands

```powershell
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleDebugAndroidTest
.\gradlew.bat :app:connectedDebugAndroidTest
.\gradlew.bat :app:assembleRelease
```

- `CLIPVAULT_SMOKE=true` enables the real-network smoke test; leave it unset for deterministic runs.
- `:app:connectedDebugAndroidTest` requires exactly one online device; check `adb devices` first.
- `:app:assembleRelease` uses debug signing while `release-signing.properties` is absent. That is expected, not a failure.
