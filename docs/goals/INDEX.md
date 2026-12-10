# Goal plans — ClipVault (SSSTikApp)

Source of truth for `/goal` runs. **The plans are written and executed in order; A, B, C, D and E are done.**

- Evidence date: 2026-12-08
- Baseline: uncommitted WIP (33 modified, 3 deleted, ~20 untracked files)
- Baseline compiler evidence: `compile2.log`, `errs_clean.txt` (93 errors, 5 files)
- Target device: `V49HZHRWQG6LFUKF` (Android 13 / API 33, arm64-v8a). **At the time of writing (2026-12-08) `adb devices` reports no connected device**, so host-only gates can run but install/launch and instrumented gates are blocked until it reconnects.
- Toolchain: Gradle 9.0.0, AGP 8.7.2, Kotlin 2.0.21, JDK 17

## Current status

| Plan | Status | Run log |
| ---- | ------ | ------- |
| A — compile recovery | `DONE` (2026-12-08) | [2026-12-08-goal-a.md](runs/2026-12-08-goal-a.md) |
| B — compression | `DONE` (2026-12-08) | [2026-12-08-goal-b.md](runs/2026-12-08-goal-b.md) |
| C — share/resolvers/library | `DONE` (2026-12-09; C5 skipped, GPL gate) | [2026-12-09-goal-c.md](runs/2026-12-09-goal-c.md) |
| D — verification | `DONE` (2026-12-09; D5 has 4 pre-existing/environment network-test failures) | [2026-12-09-goal-d.md](runs/2026-12-09-goal-d.md) |
| E — HomeScreen instrumentation | `DONE` (2026-12-09; 76/76 device tests) | [2026-12-09-goal-e.md](runs/2026-12-09-goal-e.md) |

## Plans

| Id | File | Scope | New dependencies | Gate level |
| -- | ---- | ----- | ---------------- | ---------- |
| A | [10-plan-a-compile-recovery.md](10-plan-a-compile-recovery.md) | Fix the 93 compiler errors and make the app launch. Real (not fake) FFmpeg invocation, but compression remains basic. | None | `compileDebugKotlin`, `testDebugUnitTest`, `assembleDebug`, install + launch |
| B | [20-plan-b-compression.md](20-plan-b-compression.md) | Correct, measurable video compression: progress, cancel, retry, atomic output, device test. | None | A gates + `assembleDebugAndroidTest`, `connectedDebugAndroidTest` |
| C | [30-plan-c-resolvers-library.md](30-plan-c-resolvers-library.md) | Share sheet, yt-dlp updater, WorkManager, library/downloads integration, resolver cleanup. Optional GPL-gated NewPipe. | None for C1–C4. C5 only if GPL-3.0 is approved. | A gates + lint + instrumented tests |
| D | [40-plan-d-device-verification.md](40-plan-d-device-verification.md) | Full verification matrix on `V49HZHRWQG6LFUKF`, evidence template, release APK. | Follows A–C | All gates + device smoke + logcat |
| E | [50-plan-e-home-screen-instrumentation.md](50-plan-e-home-screen-instrumentation.md) | Deterministic resolver injection, observable Compose state, fallback semantics and physical-device regression tests. | None | Host gates + `HomeScreenTest` + full connected suite |

Supporting documents:

- [DEPENDENCIES.md](DEPENDENCIES.md) — verified machine facts, SDK/JDK paths, dependency inventory, install/verify commands.
- [00-diagnosis.md](00-diagnosis.md) — mapping of every compiler error to a root cause, plus latent defects found in review.
- [runs/_TEMPLATE.md](runs/_TEMPLATE.md) — copy to `runs/<YYYY-MM-DD-HHmm>-goal-<x>.md`; a plan is not done while any `TBD` remains.

## Error budget by plan

| Plan | Fixes | Leaves broken on purpose |
| ---- | ----- | ------------------------ |
| A | all 93 compile errors, library tab, real FFmpeg call | progress, atomic output, share, share sheet, resolvers, WorkManager |
| B | compression correctness and device test | nothing compression-related |
| C | share flow, updater injection, WorkManager, direct downloads, dead code | C5 (GPL), C6b auto-compress |
| D | nothing (verification only) | — |

## Execution order

```
A  →  B  →  C1..C4  →  C5 (optional, GPL gate)  →  D
```

- **A is a hard prerequisite** for everything else: the app does not compile today.
- B and C are independent of each other once A is green, but both touch `MediaLibraryScreen.kt`; run them sequentially, never in parallel.
- D is the final gate and must run on the physical device, not only in CI.
- `diagnose` is read-only and can run at any time.

## How to run

```powershell
/goal A          # executes plan A only, after showing its task table
/goal B          # requires A to be green
/goal C          # C5 (NewPipe) stops at the GPL approval gate
/goal D          # verification only, no production edits
/goal diagnose   # re-runs the compiler and updates 00-diagnosis.md, no edits
```

`/goal` contract: read `DEPENDENCIES.md` → preflight → approval gate → execute in order → run the task verification → stop at the first failure → write `runs/<timestamp>-<goal>.md` with pasted command output.

## Delegation rules

| Work | Agent | Rule |
| ---- | ----- | ---- |
| Read-only discovery / re-diagnosis | `explore` | May read anything, writes nothing. |
| One plan task | `general` | Gets plan id, task id, exact file list, verification command. Returns command output. |
| Gates and run log | Orchestrator | Only the orchestrator records evidence and updates `Status:`. |

- One file has exactly one owner at a time.
- Two subagents never edit the same file concurrently.
- A subagent that cannot finish a task must stop and report; it must not expand scope.
- Every task finishes with a command and an exit code; "it should work" is not evidence.

## Definition of done (per plan)

1. All tasks checked, `Status:` updated.
2. Every task verification command ran and exited `0` (or produced the documented expected failure/refusal).
3. Gates ran from a clean Gradle invocation, not from an IDE.
4. `runs/<timestamp>-<goal>.md` contains the preflight, per-task rows, gate tails, device logcat excerpt and remaining risks.
5. No new dependency outside `DEPENDENCIES.md` without approval.

## Non-negotiables

- No production edit in `diagnose`; no production edit before plan approval.
- Do not delete WIP files to make the build pass. If a file is dead, mark it and ask.
- Do not change public contracts to satisfy a test.
- Do not add GPL-3.0 code (NewPipeExtractor) without an explicit licensing decision (see plan C, C5).
- Never claim a gate passed without pasted output.
- Keep analysis logs (`compile2.log`, `errs_clean.txt`, …) out of commits.
