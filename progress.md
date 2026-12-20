# MyCatPal — progress

## Current status
- **Phase**: MVP complete. M12 done (MVP finish + install on own phone), not yet committed. M11 done (c0b9e05), M10 done (254dfc7), M9 done
  (2c7495d), M8 done (c2f2168), M7 done (8bd967f), M6 done (6915da2), M5 done (f335111), M4 done
  (723f4fc), M3 done (4d23cca), M2 done (7f70970), M1 done (8cdb9ba). Pushed to GitHub
  `origin/main` (D14m0nDS/MyCatPal) up to c0b9e05.
- **Next**: commit M12; then the owner uses the app day to day and decides on post-MVP work (none
  planned; SPEC §10 out-of-scope items stay out unless SPEC is changed with the owner).
- **Done in M12**:
  - Launcher icon: adaptive icon (`mipmap-anydpi/ic_launcher*.xml`) with a vector gradient
    background and the cat traced from `design/app-icon/app-icon-source.webp` as foreground and
    monochrome (themed) layer, inside the 66 dp safe zone. `MissingApplicationIcon` is gone.
  - Error state: a finite amount whose kcal overflows (e.g. 1 followed by 308 zeros) is refused
    in the meal editor with "This amount is too large to calculate" (`validateMealKcal`, new
    `ValidationIssue.KCAL_TOO_LARGE`); no preview is shown for it. Closes the M8 known limitation
    without an amount limit (no SPEC change).
  - Empty states reviewed: Today, Foods, History, meal picker (no foods / no match) and the AI
    target section without a profile all have texts; nothing else was missing.
  - BG review: all 167 Bulgarian strings checked; nine texts used the formal "Вие" form
    ("Въведете", "Изберете", ...) while the rest of the app says "ти"; changed to "ти".
    EN-only by design: `app_name`, `amount_with_unit`.
  - Release signing: `app/build.gradle.kts` reads the git-ignored `keystore.properties`
    (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`); without it `assembleRelease` still
    builds an unsigned APK. Template: `keystore.properties.example` (committed, no secrets).
- **Build / tests** (2026-12-17, JDK 25, Gradle 9.9.4, M12):
  - New tests seen failing first (compile errors: `validateMealKcal`, `KCAL_TOO_LARGE` missing).
  - `./gradlew spotlessCheck testDebugUnitTest assembleDebug lintDebug`: BUILD SUCCESSFUL;
    357 passed, 0 failed (FoodValidationTest +2, MealEditorViewModelTest +2); lint 0 errors,
    2 warnings (GradleDependency, NewerVersionAvailable).
  - `./gradlew assembleRelease` (no keystore here): BUILD SUCCESSFUL, `app-release-unsigned.apk`.
  - 2026-12-19: the owner created the keystore (outside the repo, backed up) and
    `keystore.properties`; `assembleRelease` BUILD SUCCESSFUL; `apksigner verify` on
    `app-release.apk`: verifies, APK Signature Scheme v2, 1 signer (the owner's RSA 2048 key).
    Their terminal first used JVM 8 from PATH; fixed by setting `JAVA_HOME` to Android Studio's
    `jbr` (JDK 25).
  - 2026-12-19: installed `app-release.apk` on the owner's phone (Samsung SM-S928B, wireless
    debugging): `adb install -r` Success, versionName 0.1.0, versionCode 1. The owner ran the
    full smoke checklist on the phone (2026-12-20): all 10 items passed, themed icon included.
  - `/check` (2026-12-20): `spotlessCheck` BUILD SUCCESSFUL; `testDebugUnitTest --rerun-tasks`
    357 passed, 0 failed; `assembleDebug` BUILD SUCCESSFUL; `lintDebug` 0 errors, 2 warnings
    (GradleDependency, NewerVersionAvailable); `connectedDebugAndroidTest` skipped (no change in
    `data/` or `app/schemas/`). Diff review: no issues.
  - `./gradlew connectedDebugAndroidTest` (Medium_Phone_API_37.0): 35 passed, 0 failed.
  - `./gradlew installDebug`: the new icon shows on the emulator home screen.
- **Unverified**: a real v2 → v3 upgrade on a device
  (covered by `MigrationTest`). The midnight rollover on Today is covered only by
  `TodayViewModelTest`. M9: a rotated camera JPEG and a transparent PNG were not tried on a
  device. M10: a draft and a piece food were tried only in unit tests. M11: an invalid target
  answer and the "changed by hand" hint were tried only in unit tests.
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
- `connectedDebugAndroidTest` uninstalls the app after the run, which wipes the emulator's app
  data (foods, meals). Re-enter test data after running it, or run it before manual checks.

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
- 2026-12-16 Schema v1 → v2 (M4): new table `meal_entry` (id, local_date TEXT ISO yyyy-MM-dd,
  food_id INTEGER nullable FK → food(id) ON DELETE SET NULL, food_name_snapshot,
  energy_density_snapshot REAL, unit_snapshot TEXT, amount REAL, energy_kcal REAL, created_at,
  updated_at) with indices on local_date and food_id. `food` unchanged. Explicit `MIGRATION_1_2`
  (SQL copied from the exported 2.json), registered via `ALL_MIGRATIONS`; tested with
  `MigrationTestHelper` (data kept, schema validated, Room opens it, food delete keeps entries).
- 2026-12-16 M4 dependencies: `androidx.room:room-testing` 2.8.5 (androidTest only, approved by
  the owner). `kotlinx-serialization-core` 1.13.0 declared explicitly (already in the stack via
  navigation at 1.7.3): room-testing needs serialization-json 1.8.1, and AGP pins the androidTest
  classpath to the app's 1.7.3, which broke `MigrationTestHelper` (AbstractMethodError).
- 2026-12-16 M4 UI: Today is the start screen (date bar with previous/next day, next disabled on
  today; total card; entries in logging order); Foods opens from a top-bar button and has a back
  arrow. Add meal: dropdown picker of loggable foods (alphabetical; recency + search are M5),
  amount labelled and suffixed with the food's unit, live kcal, date button with a date picker
  that blocks future dates (also validated on save).
- 2026-12-16 M5: one meal editor (`MealEditorViewModel`/`MealEditorScreen`, replaces AddMeal) for
  add and edit; Today entries open it. Editing shows the entry's own food and frozen kcal density;
  amount/date changes reuse that snapshot (`amountEditKcal`). "Change food" opens the picker; a
  picked food replaces the whole snapshot with its current values (a different unit empties the
  amount); "Keep" returns to the original. Delete entry with confirmation.
- 2026-12-16 M5 picker: up to 5 most recently logged foods first (by entry `created_at`, edits do
  not count), then alphabetical; editable field searches name and brand, case-insensitive in the
  app locale; typing a unique full name picks it.
- 2026-12-16 M5 food delete guard: `FoodDao.deleteIfNeverLogged` deletes in one statement only if
  no entry references the food; the editor first counts entries and, for a logged food, explains
  (plural count) and offers Archive instead. No raw food delete remains in the app; the
  `ON DELETE SET NULL` FK stays as a safety net (tested with raw SQL).
- 2026-12-16 Instrumented test names must not contain commas or parentheses (D8 cannot dex such
  method names); JVM tests are not affected.
- 2026-12-16 **Schema v2 → v3** (M6, `MIGRATION_2_3`): new table `cat_profile` (id INTEGER PK,
  always 1; name TEXT NOT NULL; birth_date TEXT ISO; weight_kg REAL; neutered TEXT
  YES|NO|UNKNOWN; activity_level TEXT LOW|NORMAL|HIGH; notes TEXT; daily_target_kcal REAL;
  target_source TEXT MANUAL|AI_ESTIMATE; updated_at INTEGER NOT NULL). `food` and `meal_entry`
  unchanged. Enum keys mapped explicitly in `ProfileColumns`.
- 2026-12-16 M6 profile: the row exists only after the first save; name is required (SPEC §4),
  every other field optional; birth date not in the future; weight and target > 0 and finite.
  Neutered/activity are optional single choices (tap the selected one to clear). An empty target
  field means no target and clears its source. Saving an unchanged target keeps its source (an
  accepted AI estimate stays AI_ESTIMATE); a changed or new target becomes MANUAL; the form shows
  the resulting source live. Opened from a "Profile" button on Today's top bar.
- 2026-12-16 M6 Today target: Today shows Target and Remaining / Over target only when the profile
  has a target. The status compares whole kcal (half up, like the display), so it never shows
  "over by 0". It uses the profile's current target for any selected day; targets are not stored
  per day.
- 2026-12-16 M7 History: lists every day with entries (today included), newest first, with total,
  entry count (plural) and remaining/over against the current target. Totals are summed in Kotlin
  with `dailyTotalKcal` over entries read in Today's order (`observeDatedKcal`, a two-column
  projection, no schema change), not with SQL `SUM`, whose different float summation could round
  differently from Today at a .5 boundary. Tapping a day passes its ISO date back to Today through
  Today's back-stack saved state; Today shows it (a future date falls back to today). Opened from
  a "History" button on Today's top bar.
- 2026-12-16 M8 dependencies (approved by the owner): `kotlinx-serialization-json` 1.13.0 (same
  version as the core pin) and the Kotlin serialization compiler plugin 2.5.0 (same as Kotlin),
  for the backup JSON (SPEC §3.7) and later the AI import contracts.
- 2026-12-16 **Backup JSON contract** `mycatpal.backup` **v1** (M8, `backup/BackupDto.kt`): object
  `{schema, version, exported_at, profile, foods, entries}`; every key required (optional values
  are explicit `null`), unknown keys refused, numbers and booleans must not be quoted, no NaN.
  `profile`: null or `{name, birth_date, weight_kg, neutered yes|no|unknown, activity_level
  low|normal|high, notes, daily_target_kcal, target_source manual|ai_estimate, updated_at}`.
  `foods[]`: `{id, name, brand, unit g|ml|piece, energy_kcal (null = draft), notes, archived,
  created_at, updated_at}`. `entries[]`: `{id, local_date ISO, food_id (null or an id in foods),
  food_name, energy_density, unit, amount, energy_kcal, created_at, updated_at}`. Times are epoch
  ms. Images are never included (`image_path` becomes null on import). Import checks schema, then
  version, then types, then the same domain validators (energy errors refuse, warnings pass;
  no future dates; unique positive ids; entry kcal must match amount × density); the first problem
  is reported with its 1-based position and nothing is changed.
- 2026-12-16 M8 import replaces everything in one Room transaction (`BackupDao.replaceAll`:
  delete entries, foods, profile; insert with the file's ids), so a failure mid-way (e.g. an FK
  error) leaves the old data. The Backup screen opens from an overflow (⋮) menu on Today (SPEC says
  "in settings"; there is no settings screen yet and the top bar is full). Export uses
  `CreateDocument("application/json")` with `mycatpal-backup-<date>.json`; import uses
  `OpenDocument` (JSON, text and octet-stream, as file managers label .json differently), reads at
  most 20 MiB, then shows a confirmation with export date and counts before replacing.

- 2026-12-17 M9 dependency (approved by the owner): Coil `io.coil-kt.coil3:coil-compose`
  **3.6.3** for thumbnails of local files only (no `coil-network`, no `INTERNET`). The owner
  approved 3.7.0, but 3.7.0 pulls Compose 1.13, which needs compileSdk 37.1 (not installed, same
  reason as the Compose BOM hold); 3.6.3 is the newest on Compose 1.12. Upgrade together with
  the BOM.
- 2026-12-17 M9 images: no schema change (`food.image_path` exists since v1). Files live in
  `filesDir/images/<uuid>.jpg`; `ImageStore` only ever deletes files inside that folder.
  `AndroidImageImporter` decodes with `ImageDecoder` straight to `targetImageSize` (longest side
  1024, never enlarged, integer rounding half up, at least 1 px), software bitmap, transparent
  areas drawn on white, JPEG quality 85. The editor stores a pick immediately but the food points
  to it only after Save; a pick replaced by another pick, removed, or left unsaved when the
  editor closes (`onCleared`) is deleted. `FoodRepository` deletes the old file after an update
  that changes or removes the image, and the image of a deleted food (not when the delete guard
  refuses). `FoodDao.updateDetails` now writes `image_path` too. Unreferenced files (crash,
  cancelled import, backup import, which sets every image to null) are removed at app start and
  after a backup import (`deleteUnusedImages`); at start only files written before the start are
  touched. `FoodInput.imagePath` is required (no default). The foods list shows a 48 dp thumbnail, or the
  name's first letter on a plain tile so rows line up; the editor shows 96 dp with Add / Replace /
  Remove and an inline error when a picked image cannot be read.
- 2026-12-17 **Food JSON contract** `mycatpal.food` **v1** (M10, `aiimport/FoodImportDto.kt`,
  prompt in `domain/FoodPrompt.kt`): one object `{"schema":"mycatpal.food","version":1,"name",
  "brand","unit":"g|ml|piece","kcal_per_100","kcal_per_piece","notes"}` as in SPEC §7. Required
  keys: schema, version, name, unit; brand, notes and both energy fields may be missing or null
  (missing = null). Unknown keys, quoted numbers, NaN/Infinity or overflowing numbers (1e400) are
  refused. Only the energy field of the unit may be non-null; both null → draft. Name non-blank and
  energy checked with the manual-input validators (SPEC §6); hard limits refuse the answer,
  warnings are confirmed in the review editor on Save. A Markdown code fence around the object is
  removed; any other text around it is refused. Free text is shown as plain text in editable
  fields. The strict JSON helpers shared with the backup parser moved to `json/StrictJson.kt`.
- 2026-12-17 M10 flow: the AI assistant screen (Today ⋮ menu) shows a disclaimer, the prompt
  (English only on purpose, agreed with the owner: it is an instruction for the AI and shows the
  exact JSON; the steps and messages around it are EN + BG) with Copy, a paste field and "Review
  food". A valid answer opens the normal food editor in add mode, prefilled (route
  `foods/review?aiFood=<JSON>`, the food re-encoded as `mycatpal.food` JSON); nothing is saved
  before the user taps Save. Back returns to the pasted answer; after Save the Foods list opens.
  The packaging image section is hidden in this review (SPEC §3.6: images are never part of the
  AI flow); a photo can be added later by editing the food.
- 2026-12-17 M10 prompt energy sources (agreed with the owner, option B): EU cat food labels
  rarely print kcal, so the prompt tells the AI, in order: 1) energy on the label (kJ / 4.184);
  2) online lookup of the exact product (manufacturer page first, then a shop listing; same line,
  flavour, package size and wet/dry type, else not used); 3) estimate from the analytical
  constituents with modified Atwater (3.5 × protein + 8.5 × fat + 3.5 × carbohydrate per 100 g;
  carbohydrate = 100 − protein − fat − fibre − ash − moisture, min 0; missing ash 2.5 wet / 7 dry,
  missing moisture 80 wet / 10 dry); an estimate is always unit g. `notes` starts with the source
  (`source: label`, `source: <web address>`, `source: estimate from analytical constituents`).
  No value → both energy fields null → draft. The JSON contract itself is unchanged.
- 2026-12-17 **Target JSON contract** `mycatpal.target` **v1** (M11, `aiimport/TargetImportDto.kt`,
  prompt in `domain/TargetPrompt.kt`): `{"schema":"mycatpal.target","version":1,
  "daily_kcal_estimate","range_low","range_high","assumptions":[…],"caveats"}` as in SPEC §7.
  Required keys: schema, version, daily_kcal_estimate; the range ends, assumptions and caveats may
  be missing or null. Same strictness as the food contract (no unknown keys, no quoted numbers, no
  NaN/Infinity/overflow; a code fence is removed). The estimate and each range end pass
  `validateDailyTarget` (finite, > 0); a range must contain the estimate (range_low ≤ estimate ≤
  range_high; one end alone is allowed), else refused. Assumptions are trimmed, blank ones dropped.
  Free text is shown as plain text.
- 2026-12-17 M11 flow: the target section of the AI assistant needs a saved profile (the target
  lives in it); without one it offers "Open cat profile", and saving the profile returns to the AI
  screen (the profile route now pops only itself). The prompt (English only, like the food one)
  lists age (years and months from the birth date), weight, neutered, activity and the owner's
  notes, with "unknown"/"none" for missing fields; the cat's name and the current target are left
  out. The review card shows the estimate in an editable field, the range, assumptions, caveats
  and a vet notice; "Set as daily target" calls `ProfileRepository.setTarget`, a DAO `UPDATE` of
  only `daily_target_kcal`, `target_source` and `updated_at` (other fields are never written).
  Source AI_ESTIMATE while the number is the AI's own, MANUAL if the user changed it in the review
  (`targetSourceAfterEdit`, the same rule as the profile form). The target stays editable in the
  profile.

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
- [x] **M4 — Log a meal + Today screen**
  - `MealEntry` entity with snapshots; DB v1 → v2 with migration and `MigrationTestHelper` test
    (use the `room-migration` skill).
  - Add meal: food picker (no drafts/archived), amount labelled with the food's unit, live kcal,
    date picker (default selected day, no future dates).
  - Today: date with previous/next day, entries list, daily total.
  - Tests: snapshot creation, daily total, future-date rejection, migration test, DAO queries by
    date, add-meal ViewModel test.
  - Emulator: log meals in all three units, see the total; log a meal for yesterday and find it
    via the previous-day arrow.
- [x] **M5 — Edit/delete entries, snapshots, faster picking**
  - Edit entry amount (uses its own snapshot) or deliberately switch food (new snapshot); delete
    with confirmation.
  - Food delete allowed only if never logged, otherwise offer archive.
  - Picker: recently used first, then alphabetical, with search.
  - Tests: editing an old entry after the food's kcal changed keeps the old density; switching
    food replaces snapshot; delete guard; recent-first ordering.
  - Emulator: change a food's kcal, confirm old entries keep their kcal; edit and delete entries.
  - Claude Code practice: run `/code-review` on the M4–M5 diff.
- [x] **M6 — Cat profile + daily target**
  - Single-row `CatProfile` (schema migration), profile screen, manual daily target with source.
  - Today shows target and remaining/over only when a target is set.
  - Tests: profile/target validation, remaining/over computation, migration test, profile
    ViewModel test.
  - Emulator: set and clear the target and watch Today change; profile survives restart.
- [x] **M7 — History**
  - Past days with entries, total and target status; tap opens that day on Today.
  - Tests: per-day aggregation query, ordering, ViewModel test.
  - Emulator: several days appear with correct totals; tapping navigates.
- [x] **M8 — Backup export/import**
  - Versioned backup JSON (`mycatpal.backup` v1: profile, foods, entries; no images) via system
    file picker; import validates everything with the same domain rules and replaces all data in
    one transaction after confirmation.
  - Tests: export → import round trip, unknown version, wrong types, invalid values, nothing
    changed after a failed import.
  - Emulator: export, wipe app data, import, everything back.
- [x] **M9 — Packaging images**
  - Photo Picker, downsample/compress to app-private JPEG (~1024 px), store path, Coil thumbnail
    in foods list and edit screen; delete file on replace/food delete.
  - Tests: target-size calculation, file cleanup logic (JVM with temp dir).
  - Emulator: add, replace and remove a photo; thumbnail shows; old file is gone.
- [x] **M10 — AI food import**
  - Copyable "food from packaging" prompt; paste JSON → parse `mycatpal.food` v1 → editable
    review (same validation and warnings) → explicit save; missing kcal → draft.
  - Tests: prompt contains schema/version, full parser matrix (see `.claude/rules/tests.md`).
  - Emulator: run the prompt in an external chat, paste the answer, review and save; paste
    invalid JSON and see a clear error.
- [x] **M11 — AI daily target estimate**
  - Prompt built from profile; parse `mycatpal.target` v1; review with assumptions/caveats and
    vet disclaimer; accept sets target (source AI_ESTIMATE) without touching profile fields;
    target stays manually editable.
  - Tests: prompt builder with missing profile fields, parser matrix, accept leaves profile
    unchanged.
  - Emulator: accept an estimate, then edit the target by hand.
- [x] **M12 — MVP finish + install on own phone**
  - Empty/error states pass, BG translation review, app icon from the owner's design in
    `design/app-icon/` (see its README: adaptive + monochrome layers), release build signed with a local
    keystore (kept out of git), install on the owner's phone.
  - Tests: full suite; manual smoke checklist written here.
  - Signing: `keystore.properties` + `.jks` stay outside git; the `.jks` must be backed up (a lost
    key means the app cannot be updated in place, only uninstalled and reinstalled).
  - Manual smoke checklist (release build on the owner's phone, Bulgarian and English):
    1. Fresh install: icon looks right (also with themed icons on); Today shows the empty text.
    2. Foods: empty text; add a g food, an ml food, a piece food and a draft; search; edit;
       energy ≥ 1000/100 g refused, unusually high asks for confirmation; add, replace and
       remove a packaging photo.
    3. Today: add a meal (empty picker text when no completed food exists), amount with unit,
       kcal preview, a huge amount is refused; edit amount, change food, delete with
       confirmation; previous/next day; future date refused.
    4. Profile: save name, birth date, weight, neutered, activity, notes, target; Today shows
       target and remaining/over.
    5. History: empty text, then the logged days with totals and target difference.
    6. Food archive: a used food cannot be deleted, archive it, it leaves the picker, old meals
       keep it; unarchive.
    7. AI: copy the food prompt, paste a real answer, review and save; paste garbage → inline
       error, nothing saved. Target prompt → real answer → review → accept; profile shows AI
       source.
    8. Backup: export to a file, change data, import with confirmation, data back; a non-backup
       file is refused with nothing changed.
    9. Language: switch the per-app language EN ↔ BG; no English text left in BG.
    10. Rotate the phone on an editor: typed values stay.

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
- 2026-12-16 — M4 implemented: `MealEntry` with snapshots, DB v1 → v2 migration + migration
  tests, meal DAO/repository, Today screen (date navigation, entries, total) and Add meal screen
  (picker, unit-labelled amount, live kcal, date picker without future dates); domain, repository
  and ViewModel tests. All checks green; owner verified on the emulator; `/check` passed.
- 2026-12-16 — M5 implemented: edit/delete entries (own snapshot vs deliberate food switch),
  food delete guard with archive offer, recent-first picker with search; `/code-review` on M4–M5
  found 4 issues, all fixed with tests. All checks green; owner verified on the emulator; `/check`
  passed.
- 2026-12-16 — M6 implemented: single-row cat profile (DB v2 → v3 migration + tests), profile
  screen with optional daily target and its source, Today shows target and remaining/over;
  domain, repository, ViewModel, DAO and migration tests. All checks green; owner verified on the
  emulator; `/check` passed.
- 2026-12-16 — M7 implemented: History screen (days with entries, totals, entry count, target
  status), tap opens the day on Today; per-day summaries in domain, dated-kcal DAO query; domain,
  repository, DAO and ViewModel tests. All checks green; owner verified on the emulator; `/check`
  passed.
- 2026-12-16 — M8 implemented: backup JSON contract `mycatpal.backup` v1 (strict parser, domain
  validation, mappers), `BackupDao` snapshot and replace-all transaction, Backup screen from a new
  overflow menu on Today with system file pickers and a replace confirmation; parser, ViewModel
  and DAO tests. Checks green; export, refused invalid import and valid import tried on the
  emulator. Owner verified on the emulator; `/check` passed (one parser fix, see status).
- 2026-12-17 — M9 implemented: packaging photos through the Photo Picker, downscaled JPEG in
  app-private storage, Coil thumbnails in the food editor and list, file deletion on replace,
  remove, unsaved pick and food delete, plus a cleanup of unused files at start and after a
  backup import; domain, file store, repository, ViewModel and DAO tests. Checks green; add,
  replace, unsaved pick and delete tried on the emulator. Owner verified on the emulator; `/check`
  passed (two review fixes, see status).
- 2026-12-17 — M10 implemented: food prompt (EN only), strict `mycatpal.food` v1 parser with the
  full test matrix, AI assistant screen in the Today menu (disclaimer, copy prompt, paste, inline
  errors), review in the prefilled food editor with explicit Save. Checks green; tried on the
  emulator with a hand-typed answer.
- 2026-12-17 — M10 prompt changed to option B (label → official data online → modified Atwater
  estimate, source in `notes`); 3 new prompt tests seen failing first. Unit tests 317/0,
  `assembleDebug` and `spotlessCheck` BUILD SUCCESSFUL, `lintDebug` same 3 warnings.
- 2026-12-17 — M10 verified by the owner with a real AI chat; `/check` passed with no fixes.
- 2026-12-17 — M11 implemented: target prompt from the profile, strict `mycatpal.target` v1 parser
  with the full test matrix, target section in the AI assistant (needs a profile), review card
  with editable estimate and vet notice, accept writes only the target and its source (new DAO
  update + tests). Checks green (352 unit, 35 instrumented); tried on the emulator with a typed
  answer.
- 2026-12-17 — M11: the owner tried a real AI answer and found the review opening off screen
  (fixed: it scrolls into view); `/check` passed with one review fix (stale review after editing
  the answer).
- 2026-12-17 — M12 in progress: launcher icon from the owner's design, huge-amount kcal overflow
  refused, BG strings unified to "ти", release signing from a git-ignored keystore.properties,
  smoke checklist written. Checks green (357 unit, 35 instrumented, unsigned release build);
  signed build and phone install wait for the owner's keystore.
- 2026-12-20 — M12 done: signed release installed on the owner's phone (wireless debugging), smoke
  checklist passed on the phone; `/check` passed. MVP complete.
