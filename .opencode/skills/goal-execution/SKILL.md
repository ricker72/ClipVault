---
name: Goal Execution
description: Execute a plan from docs/goals with evidence gates, delegated tasks, dependency checks and on-device verification. Use when the user invokes /goal, asks to run a goal plan, or asks to compile/test this Android app on the connected device.
---

# Goal Execution

Use this skill when a task is already planned in `docs/goals/`.

## Contract

1. Read `docs/goals/INDEX.md` and the selected plan. Do not infer tasks.
2. Run the preflight in `docs/goals/DEPENDENCIES.md`.
3. Obtain approval if the plan is `proposed`; an explicit `/goal <id>` is approval for that plan.
4. Delegate independent tasks; keep one owner per file.
5. After every task, run its verification command and record the output.
6. Stop at the first failed gate; do not improvise a fix outside the plan.
7. Produce `docs/goals/runs/<timestamp>-<goal>.md` with commands, exit codes and output tails.
8. Never claim a gate passed without evidence.

## Environment

- Build with `JAVA_HOME=C:\Program Files\Java\jdk-17`.
- Use the Gradle wrapper (`gradlew.bat`), not a system Gradle.
- Target device: `V49HZHRWQG6LFUKF`.
- `adb`: `C:\Users\samatha\AppData\Local\Android\Sdk\platform-tools\adb.exe`.
- Do not use the `java` 25 on `PATH`.

## Delegation

- Use `explore` for read-only discovery.
- Use `general` for one task at a time with an explicit file list.
- Give every subagent: the plan id, task id, exact files, verification command, and the instruction to return command output.
- Never let two subagents edit the same file concurrently.

## Evidence format

```markdown
## Task A1
- Files: app/src/main/java/.../MainActivity.kt
- Command: .\gradlew.bat :app:compileDebugKotlin
- Exit: 0
- Output tail: ...
```
