# MyCatPal — Product Specification

This is the single source of truth for **what** the app does. Working conventions live in
`AGENTS.md`; execution status lives in `progress.md`. Change this file only with the owner's
explicit agreement.

## 1. Purpose
MyCatPal is an offline Android app for one cat on one device. It records exactly how much of a
saved food the cat ate each day and shows accurate kcal totals against an optional daily target.
There is no embedded AI. External AI is optional and works only through copied text prompts and
pasted JSON that the user reviews.

## 2. Core concepts
- **Food**: a saved product with exactly one fixed unit (`g`, `ml`, or `piece`) taken from the
  manufacturer's declaration, plus its energy density (kcal per 100 g, per 100 ml, or per 1 piece).
  There is never any unit switching, density data, or conversion between units.
  A food without confirmed energy is a **draft**: visible and editable, but it cannot be logged.
- **Meal entry**: amount eaten of one food on one local date. It snapshots the food's name, energy
  density, unit and computed kcal at save time. Editing or archiving a food never rewrites
  existing entries.
- **Daily target**: an optional kcal number, always freely editable by hand. It can be pre-filled
  from an AI estimate the user accepted. The app has no built-in or default recommendation.
- The user can create foods and log meals without ever setting a target or using AI.

## 3. Screens
1. **Today** (start screen): selected date (default today, previous/next day arrows), total kcal,
   target and remaining/over (only when a target is set), the day's entries (food, amount + unit,
   kcal), and an "Add meal" action. Tapping an entry opens it for editing.
2. **Add / edit meal**: food picker (recently used first, then alphabetical, with search; drafts
   and archived foods excluded). Amount field labelled with the food's fixed unit, live kcal
   preview, date (default = the date selected on Today; future dates refused). Save; Delete with
   confirmation for existing entries. Changing the amount of an existing entry uses its own
   snapshot; deliberately picking a different food replaces the snapshot.
3. **Foods**: active foods with draft badge and thumbnail; toggle to show archived foods.
   Add / edit food: name (required), brand (optional), unit (g / ml / piece), energy value
   (optional → draft), notes, packaging image. Archive / unarchive. Delete is allowed only for
   foods that were never logged; otherwise archive. Correcting a food's unit converts nothing.
4. **History**: past days with entries, each with total kcal and target status. Tapping a day
   opens it on Today.
5. **Cat profile**: name, birth date, weight (kg), neutered (yes / no / unknown), activity level
   (low / normal / high), notes, daily kcal target (optional, with its source shown: manual or AI
   estimate). Saved independently of any AI import.
6. **AI assistant** (optional):
   a. "Food from packaging" prompt to copy.
   b. "Daily target estimate" prompt built from profile fields.
   c. Paste JSON → validation → editable review → explicit Save.
   A visible disclaimer states that estimates need user review and veterinary guidance overrides
   them. Packaging images are never part of this flow.
7. **Backup** (in settings): export all data to a JSON file through the system file picker; import
   a JSON file, which is fully validated first and replaces all data only after explicit
   confirmation. Images are not included (stated in the UI).

## 4. Data model (logical)
- **CatProfile** (single row): name, birthDate?, weightKg?, neutered?, activityLevel?, notes?,
  dailyTargetKcal?, targetSource (MANUAL | AI_ESTIMATE)?, updatedAt.
- **Food**: id, name, brand?, unit (G | ML | PIECE), energyKcal? (per 100 for G/ML, per 1 for
  PIECE; null = draft), imagePath?, notes?, archived, createdAt, updatedAt.
- **MealEntry**: id, localDate (device-local calendar date), foodId? (nullable; entry survives food
  deletion), foodNameSnapshot, energyDensitySnapshot, unitSnapshot, amount, energyKcal,
  createdAt, updatedAt.
- Numbers are stored as Double and rounded only for display (kcal: whole numbers; amount: up to
  1 decimal).

## 5. Calculation
- G / ML: `kcal = density × amount / 100`.
- PIECE: `kcal = density × amount` (fractional pieces allowed).
- Daily total = sum of the stored `energyKcal` of that date's entries.

## 6. Validation (identical for manual, AI and backup input)
- All numbers must be finite. Amounts > 0. Completed food energy > 0.
- `g`: ≥ 1000 kcal/100 g → reject; 600 to < 1000 → explicit warning confirmation.
- `ml`: ≥ 1000 kcal/100 ml → explicit warning confirmation (no hard reject).
- `piece`: ≥ 500 kcal/piece → reject; 50 to < 500 → explicit warning confirmation.
- Daily target, if set: > 0. Weight, if set: > 0.
- Food name: non-blank after trimming.

## 7. AI JSON contract (v1, untrusted input)
Food:
```json
{"schema":"mycatpal.food","version":1,"name":"…","brand":"…|null","unit":"g|ml|piece",
 "kcal_per_100":null,"kcal_per_piece":null,"notes":"…|null"}
```
- Only the energy field that matches `unit` may be non-null (`kcal_per_100` for g/ml,
  `kcal_per_piece` for piece). Both null → saved as a draft after review.

Target:
```json
{"schema":"mycatpal.target","version":1,"daily_kcal_estimate":0,
 "range_low":null,"range_high":null,"assumptions":["…"],"caveats":"…|null"}
```
- Accepting sets the daily target with source AI_ESTIMATE and never changes profile fields.

Rules:
- Unknown schema or version, wrong types, contradictory fields, or failed validation → clear
  error, nothing saved.
- Free text is shown as plain text only; it is never executed or treated as instructions.
- A missing optional field never deletes existing data.
- DTOs, validation, prompt templates, tests and this section change together.

## 8. Images
Picked with the Android Photo Picker, downsampled and compressed (JPEG, about 1024 px longest
side) into app-private storage. Only the file path is stored. A file is deleted when it is
replaced or its food is deleted; files referenced by existing foods are kept.

## 9. Localization
All UI text in string resources. English is the default; Bulgarian translation is maintained for
every string. Language follows the system or per-app language setting.

## 10. Out of scope
Multiple cats or profiles, accounts, cloud sync or cloud backup, any network access, embedded AI
or AI SDKs, online food databases, OCR, barcode scanning, charts, weight history, leftover
calculator, calorie expenditure, smart feeder integration, notifications, analytics,
subscriptions, unit conversion or density data, built-in calorie recommendations.
