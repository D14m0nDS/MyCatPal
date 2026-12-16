# MyCatPal — working rules

Offline, single-cat Android calorie log. Product requirements: `SPEC.md` (source of truth).
Status and next step: `progress.md`.

## Project facts
- Package / applicationId: `com.mycatpal.app`
- minSdk 33, compileSdk 37, targetSdk 37; single `app` module
- Kotlin, Jetpack Compose, Material 3, Room, Coroutines/StateFlow, Kotlinx Serialization,
  Photo Picker, Coil. JVM tests: JUnit + kotlinx-coroutines-test. Formatting: Spotless + ktlint.
- No network permission, server, DI framework, cloud service, or AI SDK.

## Commands (Windows: `.\gradlew.bat`, Git Bash: `./gradlew`)
- Build: `./gradlew assembleDebug`
- Unit tests: `./gradlew testDebugUnitTest`
- Instrumented tests (emulator running): `./gradlew connectedDebugAndroidTest`
- Lint: `./gradlew lintDebug`
- Format / check format: `./gradlew spotlessApply` / `./gradlew spotlessCheck`
- Install on emulator: `./gradlew installDebug` (emulator: `Medium_Phone_API_37.0`)

## Layout
```
app/src/main/java/com/mycatpal/app/
  domain/     pure Kotlin: kcal math, validation, prompt builders (no Android imports)
  data/       Room database, entities, DAOs, repositories
  logging/ foods/ history/ profile/ aiimport/ backup/   screens + ViewModels per feature
  ui/         theme, navigation, shared components
app/src/test/          JVM unit tests
app/src/androidTest/   Room DAO and migration tests
app/schemas/           exported Room schemas (committed)
```

## Rules
1. Before work, read `progress.md`; update it at the start and end of every session and after each
   milestone (use the `progress` skill). Never mark partial work as complete.
2. Work in small, coherent increments; choose the simplest working solution; no speculative
   abstractions.
3. Calculations and validation live in `domain/` as small pure functions with unit tests. Every
   new parser or calorie rule gets tests in the same change.
4. Keep Room entities, serializable DTOs and UI state as separate types.
5. Never claim a build or test passed without running it; report the exact command and result.
6. No broad `try/catch` that hides failures. No TODO-only screens presented as done.
7. Ask before adding any dependency; justify it against a SPEC requirement.
8. All UI text goes in string resources with both English and Bulgarian values.
9. Do not change `SPEC.md` without the owner's agreement; record schema or JSON contract changes
   in `progress.md`.
10. Repository files are written in English. Talk to the owner in Bulgarian.
