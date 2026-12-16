---
name: progress
description: Update progress.md with the current milestone, real build/test results, blockers and the exact next step. Use at the start and end of every work session, after finishing a milestone, or when the owner asks for a status.
---

# Update progress.md

1. Read `progress.md` and check `git status` / `git diff --stat` to see what actually changed.
2. Update **Current status**:
   - Phase/milestone and whether it is in progress, done, or blocked.
   - Build/tests: the exact commands run this session and their real outcome
     (e.g. `testDebugUnitTest: 24 passed, 0 failed`). If nothing ran, write "not run" and why.
   - Blockers and unverified behaviour (things not tried on the emulator).
   - **Next**: one concrete step another session can start without re-planning.
3. Tick milestone checkboxes only for work that is implemented, tested and verified. Partial work
   stays unchecked with a short note.
4. Append a dated line to **Log** (today's date, absolute). Never delete historical entries.
5. Record any schema or AI JSON contract change under **Decisions**.
6. Keep it concise; no marketing language, no claims beyond what was run.
