---
name: ai-contract
description: Change the AI JSON import contract (food or target schema) and keep DTOs, validation, prompt templates, tests and SPEC section 7 in sync. Use whenever an AI import DTO, prompt template or JSON field is added, removed or changed.
---

# AI JSON contract change

1. Agree the change with the owner first; it alters `SPEC.md` §7.
2. Decide the version: a breaking change (removed/renamed field, new required field, changed
   meaning) bumps `version`; keep parsing the previous version only if the owner wants that.
3. Update, in one change:
   - the `@Serializable` DTOs in `aiimport/`
   - the DTO → review-state mapping and the `domain/` validation it calls
   - the prompt template text (it must show the exact JSON shape and version the parser expects)
   - parser tests: valid case, old/unknown version, wrong types, contradictory fields, missing
     optional fields, values failing validation
   - a prompt test asserting the template contains the current schema name and version
   - `SPEC.md` §7
4. Run `./gradlew testDebugUnitTest`.
5. Record the contract change under Decisions in `progress.md`.
