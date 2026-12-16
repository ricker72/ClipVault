# AGENTS.md

## Global Instructions

### RULE A: Verify 'pre-existing' claims with baseline run, not inspection
Never claim a test failure or bug is "pre-existing" based solely on code inspection. Always run a baseline test run at a known-good commit (e.g., the commit before your changes) and compare results. Only when the same failures appear in both runs can you legitimately call them pre-existing.

### RULE B: List both hypotheses before defending own work
When investigating a bug or regression, explicitly write down both (a) the hypothesis that your changes caused it, and (b) the hypothesis that it was pre-existing. Gather evidence for both before concluding. This prevents confirmation bias where you only look for evidence supporting "it was already broken."

### RULE C: Justify dependencies with the 3-question check before adding
Before adding any new dependency, answer and document:
1. Is this strictly necessary, or can we achieve the same with existing dependencies / stdlib?
2. Does the dependency pull in transitive deps that increase build time / APK size?
3. Is the version pinned and compatible with the current build configuration (Kotlin, AGP, Compose BOM)?

## Stack (do not change)
- Kotlin, Jetpack Compose, Material 3, Coroutines + StateFlow.
- Download: youtubedl-android (yt-dlp). Do not add a second yt-dlp wrapper.
- HTTP: OkHttp. Persistence: DataStore. Playback: Media3 ExoPlayer.
- No Hilt, Koin, or Dagger. Manual constructor injection only.

## Architecture (flat MVVM)
- ui/, data/, core/ only. No domain/, no UseCase classes.
- No Base* classes, no single-impl interfaces, no speculative abstractions.
- Rule of Three: no abstraction until 3 real usages.

## Code style
- No narrative comments. Only comment workarounds and platform quirks.
- No decorative banners. No TODO stubs. No unused imports.
- Errors via Result<T> or sealed classes at repo boundary, not generic
  try/catch in UI.

## Platform rules (do not break — fixes from real bugs)
- FacebookUrlNormalizer: single implementation in data/FacebookUrlNormalizer.kt.
  Must retry GET on HTTP 400 (Facebook returns 400 on HEAD for share URLs).
  Canonical paths include /videos/, /reel/, /watch/?v=, /stories/.
- TikTokUrlNormalizer: data/TikTokUrlNormalizer.kt.
  Handles vm.tiktok.com/, vt.tiktok.com/, tiktok.com/t/.
- yt-dlp per-platform branches in YtDlpMediaResolver.kt: YouTube, Facebook,
  TikTok. Do not remove or reorder.
- AndroidManifest.xml:
  * ACTION_SEND intent-filter: MUST NOT contain <data android:host>.
    Hosts in ACTION_SEND hide the app from the Share sheet.
  * ACTION_VIEW intent-filter: MUST contain hosts for facebook.com,
    tiktok.com, youtube.com (and variants). This restricts "Open with"
    to supported platforms only.
- Encryption: never pass a manual IV to Keystore. Use Cipher.getIV().
- Media library: files live in app-private vault (VaultStorage.getRoot()),
  not MediaStore. Never write to shared storage or Gallery.

## Output format
- Diffs only. Full file rewrites require one-line justification and stop.
- No reasoning traces, no "I analyzed..." preambles.
- Plan turn first (files + signatures, no edits). Build turn after approval.
- If a rule here conflicts with the task, stop and report before editing.

## Verification (mandatory)
- Compile: ./gradlew :app:compileDebugKotlin
- Tests: ./gradlew :app:testDebugUnitTest
- If runtime behavior affected: device test on the affected flow.
- Never declare "done" without verification.
