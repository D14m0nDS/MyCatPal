# MyCatPal — progress

## Current status
- **Phase**: M3 — done (owner's emulator check and `/check` passed 2026-12-16; ticked in the M3
  commit). M2 done (7f70970), M1 done (8cdb9ba).
- **Next**: `/feature M4` (log a meal + Today screen; first schema change v1 → v2 with migration).
- **Build / tests** (2026-12-16, JDK 25, Gradle 9.9.4):
  - `./gradlew spotlessCheck`: BUILD SUCCESSFUL
  - `./gradlew testDebugUnitTest`: 87 passed, 0 failed (KcalCalculator 5, FoodValidation 25,
    DecimalInput 12, DecimalInputText 5, DisplayFormat 5, FoodRepository 7,
    FoodEditorViewModel 27, FoodsViewModel 1)
  - `./gradlew assembleDebug`: BUILD SUCCESSFUL; no schema change (still v1)
  - `./gradlew lintDebug`: 0 errors, 2 warnings (GradleDependency: Compose BOM held back on
    purpose; MissingApplicationIcon: icon is M12)
  - `./gradlew connectedDebugAndroidTest` (Medium_Phone_API_37.0): 9 passed, 0 failed
    (FoodDaoTest 8, AppContextSmokeTest 1)
  - `./gradlew installDebug`: installed on the emulator
  - `/check` re-run: `spotlessCheck`, `testDebugUnitTest` (87 passed), `assembleDebug`,
    `lintDebug` (same 2 warnings), `connectedDebugAndroidTest` (9 passed) all BUILD SUCCESSFUL
- **Emulator (M3)**: owner confirmed 2026-12-16: completing a draft, archive and restore, delete
  with confirmation.
- **Emulator tip**: to type Cyrillic, keep the Windows layout on English and switch the language
  in Gboard on the emulator (Ctrl+Space), or show the on-screen keyboard (Alt+K). A Bulgarian
  Windows layout sends characters the emulator drops.
- **Blockers**: none.

## Environment (checked 2026-12-16)
- Android Studio installed; bundled JDK 25 at `C:\Program Files\Android\Android Studio\jbr`.
- System `java` on PATH is Java 8 and `JAVA_HOME` is unset; Claude's shell gets `JAVA_HOME` from
  `.claude/settings.local.json` (machine-specific, not committed).
- Android SDK: platform 37.0 only (no 37.1), build-tools 36.0.0; emulator AVD `Medium_Phone_API_37.0`.
- `adb` is not on PATH (`%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`).

## Decisions
- 2026-12-16 Stage 1: product spec agreed and written to `SPEC.md`. App name MyCatPal (repo was
  originally drafted as "CatCalories"); `CURSOR_START_PROMPT.md` does not exist and is replaced by
  `SPEC.md`.
- Units g / ml / piece (fixed, no conversion); draft foods allowed; AI import (food + target
  estimate) is the last MVP milestone; packaging images after core logging; local JSON backup in
  MVP; UI English + Bulgarian; log date selectable (no future dates); no leftover helper, no
  weight history.
- 2026-12-16 Stage 2: package `com.mycatpal.app`, minSdk 33, target/compile 37, Spotless + ktlint.
- 2026-12-16 M1 toolchain: Gradle 9.9.4, AGP 9.5.3 (built-in Kotlin), Kotlin 2.5.0, Spotless
  8.12.0 + ktlint 1.8.0 (android_studio style, PascalCase allowed for `@Composable`). Compose BOM
  held at 2026.09.00 (Compose 1.12): BOM 2026.11.01+ (Compose 1.13) needs compileSdk 37.1, which
  is not installed. Upgrade after installing SDK platform 37.1+ via Android Studio.
- 2026-12-16 M1 dependencies (all named in AGENTS.md project facts): activity-compose (needed for
  `setContent`), Compose ui/material3/tooling, JUnit 4, coroutines-test, androidx.test runner +
  ext-junit. No `INTERNET` permission; cloud backup and device transfer excluded via
  `data_extraction_rules.xml`.
- 2026-12-16 Claude Code hook: PostToolUse runs `.claude/hooks/spotless-kotlin.sh` on edited
  `.kt`/`.kts` files (`spotlessApply -PspotlessIdeHook=<file>`, ~1.5 s with a warm daemon); ktlint
  violations it cannot fix are sent back to Claude (exit 2).
- 2026-12-16 M2 dependencies (approved by the owner): Room 2.8.5 (runtime, ktx, compiler via KSP
  2.3.15, `androidx.room` Gradle plugin for schema export), lifecycle-viewmodel-compose and
  lifecycle-runtime-compose 2.11.1, navigation-compose 2.10.2 (string routes, no serialization
  plugin). kotlinx-coroutines-android 1.11.0 declared explicitly so the app and coroutines-test
  use the same version (transitive 1.9.0 broke `runTest` in androidTest).
- 2026-12-16 Schema: Room DB `mycatpal.db` **v1** — table `food` (id, name, brand, unit TEXT
  "G"/"ML"/"PIECE" via explicit mapping, energy_kcal REAL nullable = draft, image_path, notes,
  archived, created_at, updated_at as epoch ms). `image_path` included now (SPEC §4) to avoid a
  migration in M9. No destructive fallback.
- 2026-12-16 M2 UI choices: Foods is the start screen until Today (M4); placeholder home screen
  removed. Decimal input accepts "," or "."; display shows kcal as whole numbers and densities
  with at most 1 decimal, no digit grouping. Energy limits live in `domain/energyLimits` and the
  error/warning texts quote them. App icon source saved in `design/app-icon/` for M12.
- 2026-12-16 M3: no schema change (DB stays v1); DAO gained `observeFoods(includeArchived)`,
  `getById`, `updateDetails` (keeps image, archived flag, createdAt), `setArchived`, `delete`.
  Add and edit share one editor screen/ViewModel (`FoodEditorViewModel`, nav arg `foodId`).
  Archive/restore act immediately and close the editor (reversible, no dialog); delete needs
  confirmation. Delete is always allowed until meal entries exist; the "never logged" guard
  (SPEC §3) is M5 work. Editing shows stored energy exactly (`decimalInputText`, no rounding).

## Milestone plan
Each milestone ends with: `spotlessCheck`, `testDebugUnitTest`, `assembleDebug`, `lintDebug`
green (plus `connectedDebugAndroidTest` when `data/` changed), an emulator check by the owner,
`/check`, and a commit. Every new UI string has EN + BG values. Tick a box only when all of that
is true.

Daily real use can start after **M5**; from then on every schema change must migrate real data.

- [x] **M1 — Buildable skeleton + test infrastructure**
  - Gradle wrapper (version that runs on JDK 25), version catalog `gradle/libs.versions.toml`,
    single `app` module, package `com.mycatpal.app`, minSdk 33 / target 37.
  - Compose + Material 3 theme, one placeholder screen showing the app name; `locales_config`
    for EN/BG per-app language; no `INTERNET` permission.
  - Spotless + ktlint; JUnit + coroutines-test; AndroidX test runner for `androidTest`.
  - `.gitattributes`: `gradlew` and `*.sh` with LF line endings, `*.bat` with CRLF (the machine
    has `core.autocrlf` enabled; a CRLF `gradlew` fails in Git Bash).
  - Tests: one trivial JVM test in `domain/`, one instrumented smoke test (app context package
    name).
  - Emulator: app installs and opens, title shows in English; switching the app language to
    Bulgarian shows the Bulgarian title.
  - Claude Code practice: add a PostToolUse hook running Spotless on edited `.kt` files (if fast
    enough; otherwise document why not).
- [x] **M2 — Domain rules + add and list foods**
  - `domain/`: `FoodUnit` (G, ML, PIECE), kcal calculation, energy/amount/name validation with
    Ok / Warning / Error results (SPEC §5–6), display formatting helpers.
  - Room DB v1 with `Food` entity + DAO; schema exported to `app/schemas/`.
  - Foods list (draft badge) and Add food screen with inline errors and warning confirmation.
  - Tests: boundary tests for every threshold and unit (0, negative, NaN, ∞, just below/at
    600/1000/50/500), kcal math for g/ml/piece incl. fractional pieces; `FoodDao` androidTest;
    add-food ViewModel test.
  - Emulator: add foods in g, ml and piece; 1200 kcal/100 g is refused, 700 kcal/100 g asks to
    confirm; food without kcal shows as draft; data survives app restart.
- [x] **M3 — Edit, archive and delete foods**
  - Edit food (incl. completing a draft and correcting the unit, no conversion), archive /
    unarchive, "show archived" toggle, delete with confirmation.
  - Tests: ViewModel tests for edit/archive; DAO test for archived filtering.
  - Emulator: complete a draft, archive and restore a food, delete one.
- [ ] **M4 — Log a meal + Today screen**
  - `MealEntry` entity with snapshots; DB v1 → v2 with migration and `MigrationTestHelper` test
    (use the `room-migration` skill).
  - Add meal: food picker (no drafts/archived), amount labelled with the food's unit, live kcal,
    date picker (default selected day, no future dates).
  - Today: date with previous/next day, entries list, daily total.
  - Tests: snapshot creation, daily total, future-date rejection, migration test, DAO queries by
    date, add-meal ViewModel test.
  - Emulator: log meals in all three units, see the total; log a meal for yesterday and find it
    via the previous-day arrow.
- [ ] **M5 — Edit/delete entries, snapshots, faster picking**
  - Edit entry amount (uses its own snapshot) or deliberately switch food (new snapshot); delete
    with confirmation.
  - Food delete allowed only if never logged, otherwise offer archive.
  - Picker: recently used first, then alphabetical, with search.
  - Tests: editing an old entry after the food's kcal changed keeps the old density; switching
    food replaces snapshot; delete guard; recent-first ordering.
  - Emulator: change a food's kcal, confirm old entries keep their kcal; edit and delete entries.
  - Claude Code practice: run `/code-review` on the M4–M5 diff.
- [ ] **M6 — Cat profile + daily target**
  - Single-row `CatProfile` (schema migration), profile screen, manual daily target with source.
  - Today shows target and remaining/over only when a target is set.
  - Tests: profile/target validation, remaining/over computation, migration test, profile
    ViewModel test.
  - Emulator: set and clear the target and watch Today change; profile survives restart.
- [ ] **M7 — History**
  - Past days with entries, total and target status; tap opens that day on Today.
  - Tests: per-day aggregation query, ordering, ViewModel test.
  - Emulator: several days appear with correct totals; tapping navigates.
- [ ] **M8 — Backup export/import**
  - Versioned backup JSON (`mycatpal.backup` v1: profile, foods, entries; no images) via system
    file picker; import validates everything with the same domain rules and replaces all data in
    one transaction after confirmation.
  - Tests: export → import round trip, unknown version, wrong types, invalid values, nothing
    changed after a failed import.
  - Emulator: export, wipe app data, import, everything back.
- [ ] **M9 — Packaging images**
  - Photo Picker, downsample/compress to app-private JPEG (~1024 px), store path, Coil thumbnail
    in foods list and edit screen; delete file on replace/food delete.
  - Tests: target-size calculation, file cleanup logic (JVM with temp dir).
  - Emulator: add, replace and remove a photo; thumbnail shows; old file is gone.
- [ ] **M10 — AI food import**
  - Copyable "food from packaging" prompt; paste JSON → parse `mycatpal.food` v1 → editable
    review (same validation and warnings) → explicit save; missing kcal → draft.
  - Tests: prompt contains schema/version, full parser matrix (see `.claude/rules/tests.md`).
  - Emulator: run the prompt in an external chat, paste the answer, review and save; paste
    invalid JSON and see a clear error.
- [ ] **M11 — AI daily target estimate**
  - Prompt built from profile; parse `mycatpal.target` v1; review with assumptions/caveats and
    vet disclaimer; accept sets target (source AI_ESTIMATE) without touching profile fields;
    target stays manually editable.
  - Tests: prompt builder with missing profile fields, parser matrix, accept leaves profile
    unchanged.
  - Emulator: accept an estimate, then edit the target by hand.
- [ ] **M12 — MVP finish + install on own phone**
  - Empty/error states pass, BG translation review, app icon from the owner's design in
    `design/app-icon/` (see its README: adaptive + monochrome layers), release build signed with a local
    keystore (kept out of git), install on the owner's phone.
  - Tests: full suite; manual smoke checklist written here.

## Log
- 2026-12-16 — Stage 1 idea review and Q&A done; `SPEC.md` created.
- 2026-12-16 — Stage 2: rewrote `AGENTS.md` (Cursor references removed, product rules moved to
  `SPEC.md`); added `progress.md`, `.claude/settings.json`, `.claude/settings.local.json`,
  `.claude/rules/` (aiimport, room, tests, ui), 5 skills (progress, feature, room-migration,
  ai-contract, check), `.gitignore`. Hooks and subagents deferred until code exists.
- 2026-12-16 — Stage 3: MVP milestone plan M1–M12 written above; approved by the owner.
- 2026-12-16 — M1 implemented: Gradle wrapper + version catalog, `app` module, Compose M3 theme
  and placeholder home screen (EN/BG), `locales_config`, Spotless/ktlint, JVM + instrumented smoke
  tests, `.gitattributes`, Spotless PostToolUse hook. All checks green; owner verified on the
  emulator (EN + BG title); `/check` passed.
- 2026-12-16 — M2 implemented: domain (FoodUnit, kcal math, validation with limits, decimal
  input parser, display formatting), Room v1 `food` table + DAO + repository, Foods list and Add
  food screens with Navigation Compose, EN/BG strings; owner's app icon saved to
  `design/app-icon/`. All checks green; owner verified on the emulator (incl. Cyrillic input via
  Gboard); `/check` passed.
- 2026-12-16 — M3 implemented: food editor for add + edit (complete a draft, correct the unit
  without conversion), archive/restore, "Show archived" filter chip with archived badge, delete
  with confirmation; DAO/repository/ViewModel tests. All checks green; owner verified on the
  emulator; `/check` passed.
