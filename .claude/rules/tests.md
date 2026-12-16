---
paths:
  - "**/src/test/**"
  - "**/src/androidTest/**"
---

# Test rules

- `src/test` = JVM tests (domain, parsers, ViewModels, prompt builders); no Android framework.
  `src/androidTest` = Room DAO and migration tests on the emulator.
- Name tests by behaviour: `` `rejects 1000 kcal per 100 g`() ``.
- Validation tests cover each boundary on both sides: 0, negative, NaN/Infinity, just below and at
  every warning/reject threshold, for g, ml and piece.
- Parser tests cover: valid v1, unknown schema/version, wrong types, contradictory unit/energy
  fields, missing optional fields, extra unknown keys, values failing validation.
- Use `runTest` and fakes over mocks; no new test library without asking.
- Fix the code, not the assertion, when a test exposes a real defect. Never delete or weaken a
  test just to get green.
