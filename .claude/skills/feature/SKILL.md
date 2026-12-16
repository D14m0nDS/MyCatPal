---
name: feature
description: Implement one milestone or feature from progress.md end to end with tests. Manual only.
argument-hint: "<milestone or feature name>"
disable-model-invocation: true
---

# Implement a feature: $ARGUMENTS

1. Read `progress.md` (the milestone's expected result and tests) and the relevant `SPEC.md`
   sections. If the milestone is unclear or contradicts SPEC, stop and ask.
2. Mark the milestone "in progress" in `progress.md`.
3. Look at the existing code in the affected packages; reuse what is there.
4. Domain first: write unit tests for any new calculation, validation or parsing in `domain/`,
   run them and see them fail, then implement until they pass.
5. Data layer next (entities/DAOs/repository). Any schema change → follow the `room-migration`
   skill.
6. UI last: ViewModel with `StateFlow`, screen with EN + BG strings. Keep the increment small.
7. Run, in this order, and fix what fails:
   `./gradlew spotlessApply`, `./gradlew testDebugUnitTest`, `./gradlew assembleDebug`,
   `./gradlew lintDebug`.
8. Tell the owner exactly what to try on the emulator (`./gradlew installDebug`) to verify the
   milestone result.
9. Update `progress.md` with the `progress` skill. Do not commit; suggest `/check` first.
