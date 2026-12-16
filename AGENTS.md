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

## Refactoring Campaign Lessons (R1-R5b)

These rules reflect lessons learned during the recovery campaign:
- **VaultStorage.root privacy bug**: Was claimed "not introduced by changes" but was actually introduced by making the field private without updating callers.
- **8 test failures**: Claimed "pre-existing" without running baseline verification at a known-good commit.
- **lifecycle-viewmodel-compose dependency**: Added without justification; the stub could have used `remember { }` directly, making the dependency unnecessary.