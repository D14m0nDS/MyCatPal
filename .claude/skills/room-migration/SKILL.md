---
name: room-migration
description: Change the Room database schema safely - bump version, write an explicit Migration, export schema and add a migration test. Use whenever a Room entity, column, index or table is added, removed or changed.
---

# Room schema change

Real meal history lives in this database; never lose it.

1. Confirm the change is needed by SPEC. Note the current `version` in the `@Database` class and
   that `app/schemas/<db>/<version>.json` exists (if not, build once before changing anything).
2. Change the entity/entities.
3. Increase `version` by exactly 1.
4. Add `MIGRATION_<old>_<new>` with explicit SQL (`ALTER TABLE`, or create-copy-drop-rename for
   changes SQLite cannot alter). Register it in the database builder. Never add
   `fallbackToDestructiveMigration`. Prefer `@AutoMigration` only for trivial additive changes,
   and still test it.
5. `./gradlew assembleDebug` to export the new schema JSON; verify the new file in `app/schemas/`.
6. Add an `androidTest` using `MigrationTestHelper`: create DB at old version, insert
   representative rows (including entries with snapshots), migrate, assert data is intact and new
   columns have the intended defaults.
7. Run `./gradlew connectedDebugAndroidTest` (emulator must be running) and the unit tests.
8. Record the schema change (old → new version, what changed) under Decisions in `progress.md`.
