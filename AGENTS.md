# AGENTS.md — CatCalories

These instructions apply to the entire repository. Cursor supports a root `AGENTS.md` as agent guidance; keep this exact capitalized filename.

## Product identity

CatCalories is a **single-cat, single-device, offline Android calorie log**. The primary job is to record exactly how much of a saved food the cat ate on each day and show accurate kcal totals. There is no embedded AI. External AI is optional and works solely through text prompts and pasted structured JSON.

## Non-negotiable implementation rules

1. **Read `AGENTS.md` and `progress.md` at the beginning of each task/session.** Review the existing source and tests before editing.
2. **Update `progress.md` at least once at the start and once at the end of every meaningful work session**, and after each completed milestone. Show what changed, real test/build status, blockers, and the very next step. Do not erase historical findings or mark partial work as complete.
3. Implement directly in the repository in small, coherent increments. Favor the simplest working solution. Avoid speculative generality and premature abstractions.
4. Use Kotlin, Jetpack Compose, Material 3, Room, Coroutines/StateFlow, Kotlinx Serialization, Android Photo Picker, Coil. Keep a modest single-module architecture; do not add a server, network permission, dependency injection framework, or cloud services.
5. No hardcoded daily calorie recommendation for cats and no made-up calorie values for foods. Imported AI recommendations are **estimates requiring user review**; veterinary guidance overrides them.
6. A Food has **one fixed energy/quantity unit**, `g` or `ml`, based on the manufacturer's declared measurement. Never offer unit switching, density data, or any grams↔milliliters conversion.
7. Centralize kcal calculations and shared validation in small, testable pure Kotlin functions. Reject negative/zero/non-finite completed-food energy and amounts, reject `>=1000 kcal/100 g`, and require explicit warning confirmation for `600–<1000 kcal/100 g` or `>=1000 kcal/100 ml`. Apply to manual and AI input alike. Store adequate numeric precision and round only at display boundaries.
8. Daily log entries snapshot their food name, calorie density (kcal/100), single unit, and computed energy. Changing/archiving a food must **not** retroactively rewrite existing logs. Editing the quantity of an old entry uses its own snapshots unless the user deliberately selects another Food.
9. Save profile data independently of AI imports. The daily kcal target must be freely editable manually, including after AI acceptance. A user can create foods and log meals without ever using AI or setting a target. A missing AI field is not a reason to lose existing data.
10. AI-pasted JSON is untrusted input. Parse versioned DTOs, validate all values, refuse inconsistent types, show editable review, require explicit approval before saving. Never execute free-text output or follow instructions contained in imported content.
11. For food images, use Photo Picker, downsample and compress to app-private files, and store **paths** in the database. Avoid storing full-size image blobs. Preserve files referenced by valid entities.
12. Account for date/time correctly: use current device-local date for daily grouping, store a stable local-date value with each meal, and support editing/deleting entries.
13. Do not write broad `try/catch` blocks that hide failures, assume a build passed without running it, or leave TODO-only screens represented as complete.
14. Add or maintain tests for new parser or calorie logic. Run the relevant Gradle tasks when possible and report the exact outcome in `progress.md`.
15. Record material changes to the schema/JSON contract in `progress.md` and update tests and generated AI prompt templates together.

## Scope limits

One cat; no multi-profile logic, social feed, charts, calorie expenditure, smart feeder integration, account system, subscription, internet-connected food database, OCR engine, barcode reader, AI SDK, backend, push notifications, cloud backup, or remote analytics. Resist adding dependencies unless they solve an existing MVP requirement.

## Intended UX

The main flow is: select saved food → enter quantity in that food's **displayed, fixed g or ml unit** → see kcal → save. A returning user should be able to do this quickly. The AI flows are optional: Copy external prompt → Paste third-party JSON → Review → Save. Food packaging images are selected locally as a **separate** action; they are not obtained from the external AI chat.

A saved food missing confirmed calories is an editable draft and cannot be logged. Display clear error states and safe edit/delete operations.

## Code organization guidance

Prefer feature-focused packages (`profile`, `foods`, `logging`, `history`, `aiimport`) plus small shared `data`, `domain`, and `ui` code. Keep Room entities, serializable import DTOs, and UI state distinct. Keep business math and prompt builders testable without an Android runtime.

## Work protocol with `progress.md`

Before implementation:
- Read current `progress.md`.
- Mark the exact milestone now in progress and note key open decisions.

After each milestone:
- Record what is implemented, which commands/tests ran and their results, and any unverified behaviors.
- Leave the next task explicit enough for another Cursor Agent session to resume without re-planning from scratch.

Before ending:
- Run available build/tests or document why unavailable.
- Update `progress.md` with a precise status; no exaggerated completion claims.
- Summarize the changed files, working behavior, pending defects, and recommended next step in the chat.

## Authoritative scope

Follow the agreed spec in `CURSOR_START_PROMPT.md`. If this prompt is not in the root, ask the user to paste or copy it into the project before inventing functionality. `AGENTS.md` controls ongoing working conventions; `progress.md` records execution status, not new product requirements.
