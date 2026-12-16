---
name: check
description: Pre-commit check - format, unit tests, build, lint, diff review against SPEC and AGENTS rules, progress.md up to date. Manual only.
disable-model-invocation: true
---

# Pre-commit check

Run each step and report its real result; stop at the first failure and explain it.

1. `./gradlew spotlessCheck` (if it fails, run `spotlessApply` and report what changed).
2. `./gradlew testDebugUnitTest`
3. `./gradlew assembleDebug`
4. `./gradlew lintDebug` — report new errors/warnings, not the whole report.
5. If files under `data/` or `app/schemas/` changed and an emulator is running:
   `./gradlew connectedDebugAndroidTest`; otherwise say it was skipped.
6. Review `git diff` (staged and unstaged) for:
   - behaviour that contradicts `SPEC.md` (units, snapshots, validation thresholds, out of scope)
   - hardcoded UI strings or a string missing its Bulgarian value
   - broad `try/catch`, leftover debug code, new dependencies not agreed
   - schema change without migration + test; contract change without prompt + tests
   - secrets or machine-specific files (`local.properties`, `settings.local.json`, keystores)
7. Confirm `progress.md` reflects this change and the real results above.
8. Summarize: pass/fail per step, issues found, and a proposed commit message. Do not commit
   unless the owner says so.
