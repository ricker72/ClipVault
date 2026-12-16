# Refactoring Campaign Lessons (R1-R5b)

These rules reflect lessons learned during the recovery campaign:

- **VaultStorage.root privacy bug**: Was claimed "not introduced by changes" but was actually introduced by making the field private without updating callers.
- **8 test failures**: Claimed "pre-existing" without running baseline verification at a known-good commit.
- **lifecycle-viewmodel-compose dependency**: Added without justification; the stub could have used `remember { }` directly, making the dependency unnecessary.