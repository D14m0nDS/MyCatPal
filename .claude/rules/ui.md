---
paths:
  - "**/*Screen.kt"
  - "**/ui/**"
  - "app/src/main/res/**"
---

# UI rules

- No hardcoded user-visible text in Kotlin. Every new string goes into `values/strings.xml`
  (English) **and** `values-bg/strings.xml` (Bulgarian) in the same change.
- Use plurals resources for counts.
- Amount fields always show the food's fixed unit label (g / ml / piece); never offer unit choice
  at logging time.
- Round only for display: kcal as whole numbers, amounts up to 1 decimal, locale-aware formatting.
- Screens take state + event lambdas; ViewModels expose `StateFlow`. Keep composables previewable.
- Destructive actions (delete entry, delete food, import backup) need a confirmation dialog.
- Validation errors and warnings are shown inline next to the field.
