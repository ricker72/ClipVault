# Run log — Goal <A|B|C|D> — <YYYY-MM-DD HH:mm>

Copy this file to `docs/goals/runs/<YYYY-MM-DD-HHmm>-goal-<x>.md` and fill every
section. A plan is **not** done while any `TBD` remains.

## 1. Identity

| Field | Value |
| ----- | ----- |
| Plan | `<link to docs/goals/xx-plan-*.md>` |
| Executor | `<orchestrator model>` |
| Started | `<ISO timestamp>` |
| Finished | `<ISO timestamp>` |
| Working tree HEAD | `<git rev-parse HEAD>` |
| Branch | `<git branch --show-current>` |
| Device | `V49HZHRWQG6LFUKF` — `<model>`, Android `<version>` / API `<level>`, `<abi>` |

## 2. Working-tree state

```text
<git status --short>
```

Notes on uncommitted work that is intentionally left untouched:

- `<file>` — `<reason>`

## 3. Preflight evidence

```text
$env:JAVA_HOME
<output>

java -version
<output>

Get-Content local.properties
<output>

adb devices
<output>

.\gradlew.bat --version
<output>
```

Preflight verdict: `PASS` / `FAIL` — `<one line>`

## 4. Task execution table

| Task | Owner (agent) | Files changed | Command run | Exit | Result |
| ---- | ------------- | ------------- | ----------- | ---- | ------ |
| A0 | orchestrator | `.gitignore`, snapshot | `git status --short` | 0 | PASS |
| A1 | general | `data/FfmpegCommandBuilder.kt`, `data/VideoCompressor.kt`, `ui/compress/VideoCompressionViewModel.kt` | `:app:compileDebugKotlin` | | |
| … | | | | | |

Only include tasks that belong to the plan being executed.

## 5. Gate results

Paste the tail (20–40 lines) of each command, plus its exit code.

### G1 — `<command>`

```text
<tail>
```

Exit: `<code>` — Verdict: `PASS` / `FAIL`

### G2 — `<command>`

```text
<tail>
```

Exit: `<code>` — Verdict: `PASS` / `FAIL`

## 6. Unit test totals

```text
tests=<n> failures=<n> errors=<n> skipped=<n>
```

Source: `app/build/test-results/testDebugUnitTest/*.xml` (sum of `testsuite` attributes).

## 7. Instrumented test results

```text
<path to app/build/reports/androidTests/connected/index.html>
tests=<n> failed=<n> skipped=<n>
```

Failing classes (if any) and the single-class re-run result:

```text
<command>
<tail>
```

## 8. Device acceptance matrix

Install command used:

```powershell
<command>
```

| Id | Check | Verdict | Evidence (logcat line / note) |
| -- | ----- | ------- | ----------------------------- |
| A1 | App launches without crash | | |
| A2 | All tabs render | | |
| … | | | |

Runtime hygiene:

```text
<adb logcat -d -s ClipVault AndroidRuntime:E | Select-Object -Last 80>
```

No `FATAL EXCEPTION`: `YES` / `NO`
Orphan ffmpeg processes: `NONE` / `<list>`

## 9. Deviations from the plan

| Plan step | What actually happened | Why | Impact |
| --------- | ---------------------- | --- | ------ |
| | | | |

If a task was skipped, say `SKIPPED` and why. Never silently drop a step.

## 10. Open risks carried forward

| Id | Risk | Owner decision needed |
| -- | ---- | --------------------- |
| L14 | Release APK debug-signed (`release-signing.properties` absent) | yes |
| L15 | Gradle 9.0.0 + AGP 8.7.2 outside support matrix | no (builds today) |
| L6 | NewPipeExtractor GPL-3.0 (only if C5 ran) | yes |
| | | |

## 11. Final status

- Plan status: `PASS` / `PASS WITH FOLLOW-UPS` / `FAIL`
- INDEX updated: `YES` / `NO`
- Analysis logs kept out of commits: `YES` / `NO`
- Commit(s) created (if any):

```text
<git log --oneline -n 3>
```

## 12. Next action

`<one paragraph: the next plan to run, or the exact follow-up task ids>`
