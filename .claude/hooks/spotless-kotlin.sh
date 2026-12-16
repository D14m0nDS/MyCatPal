#!/usr/bin/env bash
# PostToolUse hook: format the edited Kotlin file with Spotless (ktlint) via the Gradle daemon.
# Exit 2 sends Spotless errors (e.g. ktlint violations it cannot auto-fix) back to Claude.
input="$(cat)"
file="$(printf '%s' "$input" | grep -oE '"file_path" *: *"[^"]*"' | head -1 \
  | sed -E 's/^"file_path" *: *"(.*)"$/\1/' | sed 's#\\\\#/#g')"
case "$file" in
  *.kt | *.kts) ;;
  *) exit 0 ;;
esac
cd "${CLAUDE_PROJECT_DIR:-.}" || exit 0
if ! out="$(./gradlew spotlessApply -PspotlessIdeHook="$file" --no-configuration-cache -q 2>&1)"; then
  printf 'Spotless failed for %s:\n' "$file" >&2
  printf '%s\n' "$out" | grep -vE '^[[:space:]]+at |ShortcutException|^\* Try:|^> (Run|Get) ' >&2
  exit 2
fi
exit 0
