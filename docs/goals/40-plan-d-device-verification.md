# Plan D — Full verification matrix and device acceptance

Status: **DONE** (2026-12-09; D5 has 4 pre-existing/environment network-test failures)
Owner: goal orchestrator (`/goal D`)
Depends on: A, B, C (C5 only if approved)
Nature: **verification only** — no production edits except fixes explicitly requested after a failure report

## Goal

Prove, with pasted command output, that the app:

1. builds from a clean Gradle invocation;
2. passes JVM unit tests and lint;
3. builds debug + instrumented + release APKs;
4. passes instrumented tests on the physical device `V49HZHRWQG6LFUKF`;
5. passes a manual acceptance matrix for compile recovery (A), compression (B) and share/resolvers/library (C);
6. leaves no fatal `AndroidRuntime` entry and no orphan FFmpeg process.

This plan produces the final `docs/goals/runs/<timestamp>-goal-d.md` that closes the cycle.

## Preflight — paste into the run log

```powershell
$env:JAVA_HOME
& "$env:JAVA_HOME\bin\java.exe" -version
Get-Content local.properties
& "C:\Users\samatha\AppData\Local\Android\Sdk\platform-tools\adb.exe" devices
.\gradlew.bat --version
```

Hard requirements (from `DEPENDENCIES.md`):

| Check | Required | Action if wrong |
| ----- | -------- | --------------- |
| `JAVA_HOME` | `C:\Program Files\Java\jdk-17` | Set it for the session: `$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"` |
| `java -version` under `JAVA_HOME` | `17.x` | Do not use the `java` 25 on `PATH`; Gradle must run on 17 |
| `local.properties` | `sdk.dir=C\:\\Users\\samatha\\AppData\\Local\\Android\\Sdk` | Recreate the line; never guess |
| `adb devices` | exactly one `device` line for `V49HZHRWQG6LFUKF` | Reconnect USB, accept the RSA prompt, `adb kill-server && adb start-server` |
| Gradle | `9.0.0`, launcher JVM `17.0.12` | Stop; do not change the wrapper in verification mode |

If an SDK package is missing, install it with **Android Studio → SDK Manager** (or place official `commandline-tools` under `%LOCALAPPDATA%\Android\Sdk\cmdline-tools\latest` so `sdkmanager.bat` exists). Required for this project: `platforms;android-35`, `build-tools;35.0.0`, `platform-tools`. The project has no `externalNativeBuild`, so the NDK is not needed. Verify without `sdkmanager`:

```powershell
$sdk = "C:\Users\samatha\AppData\Local\Android\Sdk"
Test-Path "$sdk\platforms\android-35\android.jar"
Test-Path "$sdk\build-tools\35.0.0\aapt2.exe"
Test-Path "$sdk\platform-tools\adb.exe"
```

All three must print `True`.

## Gate matrix

Run in this order from the repository root. **Stop at the first non-zero exit** and follow the failure protocol below.

| # | Gate | Command | Expected |
| - | ---- | ------- | -------- |
| D1 | Clean compile | `.\gradlew.bat clean :app:compileDebugKotlin` | `BUILD SUCCESSFUL`, exit `0` |
| D2 | JVM unit tests | `.\gradlew.bat :app:testDebugUnitTest` | `BUILD SUCCESSFUL`; XML results in `app/build/test-results/testDebugUnitTest/` |
| D3 | Lint | `.\gradlew.bat :app:lintDebug` | exit `0`; report at `app/build/reports/lint-results-debug.html` |
| D4 | Debug APK + test APK | `.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest` | both APKs exist |
| D5 | Instrumented tests | `.\gradlew.bat :app:connectedDebugAndroidTest` | `BUILD SUCCESSFUL`; no failed/errored tests |
| D6 | Release APK | `.\gradlew.bat :app:assembleRelease` | `app/build/outputs/apk/release/clipvault.apk` exists |
| D7 | Device smoke | manual matrix below | all items pass |
| D8 | Runtime hygiene | logcat/process checks below | no fatal exception, no orphan ffmpeg |

### D1 notes

- `clean` removes `app/build`, so every later gate is a true fresh build.
- Record the wall-clock time; a cold build on this machine is several minutes.
- Capture the full log:

```powershell
.\gradlew.bat clean :app:compileDebugKotlin 2>&1 | Tee-Object -FilePath docs\goals\runs\gate-d1.log
```

- Confirm zero `^e: ` lines:

```powershell
Select-String -Path docs\goals\runs\gate-d1.log -Pattern "^e: " | Measure-Object
```

Expected `Count = 0`.

### D2 notes

- Known baseline before Plan A: **33 JVM test files**. Count the executed tests from the XML:

```powershell
$xml = Get-ChildItem app\build\test-results\testDebugUnitTest\*.xml
$tests = ($xml | ForEach-Object { [xml](Get-Content $_.FullName) } | ForEach-Object { [int]$_.testsuite.tests } | Measure-Object -Sum).Sum
$failures = ($xml | ForEach-Object { [xml](Get-Content $_.FullName) } | ForEach-Object { [int]$_.testsuite.failures + [int]$_.testsuite.errors } | Measure-Object -Sum).Sum
"tests=$tests failures=$failures"
```

Expected: `failures=0`. Record the total; do not compare to the stale README counts.

- The smoke test only runs with `CLIPVAULT_SMOKE=true`; leave it unset for deterministic evidence.

### D3 notes

- Lint errors are release blockers; warnings are not, but each warning must be triaged in the run log (pre-existing vs introduced by A–C).
- Save the text report:

```powershell
Copy-Item app\build\reports\lint-results-debug.txt docs\goals\runs\lint-d3.txt -ErrorAction SilentlyContinue
```

- If lint fails on a **pre-existing** issue unrelated to A–C, do not silence it with `abortOnError = false`. Record it as a finding and ask the user whether to fix it in scope.

### D4 notes

- Verify file sizes; the debug APK includes three ABIs:

```powershell
Get-ChildItem app\build\outputs\apk\debug\app-debug.apk, app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk |
    Select-Object FullName, Length
```

### D5 notes

- Exactly one device must be online:

```powershell
& $adb devices
```

- Run the full suite once. If a class fails, re-run **only that class** to distinguish flakiness from a real failure:

```powershell
.\gradlew.bat :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=io.github.ricker72.clipvault.<ClassName>
```

- Copy the report:

```powershell
Copy-Item -Recurse app\build\reports\androidTests\connected docs\goals\runs\androidTests-d5 -ErrorAction SilentlyContinue
```

- The compression test from Plan B (`VideoCompressorDeviceTest`) must be in the passing list. If Plan B was not executed, record that explicitly instead of claiming it passed.

### D6 notes

- `release-signing.properties` is absent, so `assembleRelease` falls back to the debug signing config (`app/build.gradle.kts` lines 38–56). That is **expected**; record it as risk L14.
- The APK name must be `clipvault.apk` (CI enforces this):

```powershell
Get-ChildItem app\build\outputs\apk\release
```

- Do not create or commit a keystore in this plan.
- Gradle 9.0.0 + AGP 8.7.2 is outside the official support matrix (risk L15). D does not change versions; record the versions in the log.

## D7 — Manual device acceptance matrix

Install the fresh debug APK:

```powershell
$adb = "C:\Users\samatha\AppData\Local\Android\Sdk\platform-tools\adb.exe"
& $adb uninstall io.github.ricker72.clipvault | Out-Null   # optional clean install
& $adb install -r app\build\outputs\apk\debug\app-debug.apk
& $adb shell am force-stop io.github.ricker72.clipvault
& $adb logcat -c
& $adb shell am start -n io.github.ricker72.clipvault/.MainActivity
```

> A clean uninstall deletes the app's private files. If the user wants to test existing downloads, use `install -r` only.

### A — Compile recovery / navigation

| # | Action | Pass criterion |
| - | ------ | -------------- |
| A1 | Launch app | Home renders; no crash dialog |
| A2 | Tap Downloads / Library / Settings / Home | Each screen renders; bottom bar selection follows |
| A3 | Press system Back on a non-Home tab | Returns to Home (existing `BackHandler`) |
| A4 | Rotate on each tab | No crash; tab and scroll state survive |
| A5 | Toggle dark/AMOLED and language in Settings | No crash; strings resolve |

### B — Compression (skip only if Plan B not executed, and say so)

| # | Action | Pass criterion |
| - | ------ | -------------- |
| B1 | Downloads → finished video → Compress | Sheet opens with 3 presets |
| B2 | Start compression of a 10–30 s clip | Progress advances through intermediate values |
| B3 | Cancel mid-run | Sheet returns to idle; no new file; no ffmpeg process |
| B4 | Complete compression | Success sheet shows original/new MB and savings |
| B5 | Share | System chooser opens; target app can read the video |
| B6 | Open | A player starts |
| B7 | Enable "replace original" (if exposed) | Original path contains the compressed, playable file; no leftover temp |
| B8 | Compress a clip with unusual/absent audio | Either succeeds or shows a clear error; never a 0-byte success |

Process check after B3/B8:

```powershell
& $adb shell ps -A | Select-String "ffmpeg|libffmpeg"
```

Expected: no match when idle.

### C — Share, resolvers, updater, library, direct downloads

| # | Action | Pass criterion |
| - | ------ | -------------- |
| C1 | Share a public YouTube link into ClipVault | Spinner ends in qualities or a clear error (no infinite spinner) |
| C2 | Share a public TikTok link | Same |
| C3 | Trigger external consent → Allow | Resolution continues; no infinite spinner |
| C4 | Enqueue from the share sheet | Record appears in Downloads and in Library |
| C5 | Force-stop and relaunch | App opens; no WorkManager double-init crash |
| C6 | Library search / category filter | Lists update; empty state is accurate |
| C7 | Library Open | Opens the file (content URI, no `FileUriExposedException`) |
| C8 | Library Share | Chooser opens; recipient can read |
| C9 | Library Remove | Record disappears; the physical file is **not** deleted |
| C10 | Direct yt-dlp section (if C8 implemented) | Download completes and appears in Downloads/Library |
| C11 | Airplane mode → resolve | Clear error, no crash, no stuck spinner |

### D8 — Runtime hygiene

```powershell
& $adb logcat -d -s ClipVault AndroidRuntime:E WorkManager:E | Select-Object -Last 150
& $adb shell dumpsys activity processes | Select-String "io.github.ricker72.clipvault"
& $adb shell dumpsys jobscheduler | Select-String "io.github.ricker72.clipvault"
```

Checks:

- No `FATAL EXCEPTION`, no `AndroidRuntime` stack trace.
- No `IllegalStateException: WorkManager is already initialized`.
- The app process is alive after the smoke matrix; no ANR in `adb logcat -d | Select-String "ANR in io.github.ricker72.clipvault"`.
- The periodic resolver job is scheduled (may require waiting for the system to persist it).

Optional stability pass (not a gate unless the user asks): run the compression + share flow 5 times; check for leaked processes and increasing memory:

```powershell
& $adb shell dumpsys meminfo io.github.ricker72.clipvault | Select-String "TOTAL PSS"
```

## Failure protocol

1. Stop immediately; do not run later gates.
2. Record: gate id, exact command, exit code, first 40 lines and last 40 lines of output.
3. Classify: `A/B/C regression`, `pre-existing`, `environment`, or `flaky`.
4. For a regression, reopen the owning plan task and fix only that file set; re-run the single gate.
5. For flakiness, re-run the class twice; attach both results.
6. Never:
   - disable a failing test,
   - add `abortOnError = false`,
   - delete WIP files,
   - change SDK/Gradle/AGP versions,
   - claim a pass without pasted output.

## Evidence bundle

Write `docs/goals/runs/<YYYY-MM-DD-HHmm>-goal-d.md` from `runs/TEMPLATE.md` and include:

- preflight output;
- D1–D6 command + exit code + tail (20–40 lines each);
- unit test totals (`tests=`, `failures=`);
- lint summary (errors/warnings counts and triage);
- APK paths and sizes;
- connected test result path and pass/fail counts;
- D7 matrix with `PASS/FAIL/SKIP` and a one-line note per row;
- logcat excerpt (no secrets, no personal paths beyond the app package);
- remaining risks (L14 debug signing, L15 Gradle/AGP pair, C5 GPL decision, PoToken);
- exact commit/working-tree state (`git status --short`, `git rev-parse HEAD`).

Update `docs/goals/INDEX.md`:

```markdown
| A | ... | Status: PASS (run file) |
```

## Definition of done

- [ ] Preflight matches `DEPENDENCIES.md`.
- [ ] D1–D6 exit `0` from a clean build.
- [ ] D5 includes the compression device test (or an explicit SKIP with reason).
- [ ] D7 matrix fully marked; any FAIL has an owning plan task.
- [ ] D8 shows no fatal exception and no orphan ffmpeg.
- [ ] Run log and INDEX updated.
- [ ] No analysis logs (`compile2.log`, `gate-d1.log`, `errs_clean.txt`, …) added to a commit.

## Risks and known limitations

| Id | Risk | Status in D |
| -- | ---- | ----------- |
| L14 | Release APK is debug-signed because `release-signing.properties` is absent | Accepted for local evidence; production release needs a real keystore and a signing decision |
| L15 | Gradle 9.0.0 + AGP 8.7.2 is outside the support matrix | Builds today; do not change in D |
| L6 | NewPipeExtractor is GPL-3.0 | Only present if C5 was explicitly approved |
| — | NewPipe PoToken gaps can reduce YouTube stream availability | yt-dlp fallback; record observed behavior |
| — | Instrumented suite runtime on a physical device | Budget 10–20 min; run the compression class separately if needed |
| — | Device storage/permissions | Keep at least 2 GB free for APKs and test videos |

## What D does **not** do

- It does not implement features, refactor, or "clean up" code.
- It does not change dependency versions, SDK levels, signing, or CI.
- It does not run on an emulator as a substitute for the physical device. CI on an emulator is complementary, not acceptance evidence.
