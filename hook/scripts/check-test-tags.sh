#!/usr/bin/env bash
# Usage:
#   scripts/check-test-tags.sh File.kt ...   check these files (pre-commit)
#   scripts/check-test-tags.sh --all         check the whole repo (CI)
#   scripts/check-test-tags.sh --baseline    accept all current findings
# Set TEST_TAGS_WARN=1 to print findings without failing.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

DETEKT="${DETEKT_CLI:-.tools/detekt-cli-1.23.8/bin/detekt-cli}"
PLUGIN="${TEST_TAGS_JAR:-.tools/detekt-test-tags.jar}"
CONFIG="config/detekt/test-tags.yml"
TEAM_CONFIG="config/detekt/test-tags-team.yml"
BASELINE="config/detekt/test-tags-baseline.xml"

if [[ ! -x "$DETEKT" || ! -f "$PLUGIN" ]]; then
  echo "Test tag check is not set up. Run: scripts/setup-test-tags.sh" >&2
  exit 1
fi

# detekt gives the last file priority, so team settings win.
if [[ -f "$TEAM_CONFIG" ]]; then
  CONFIG="$CONFIG,$TEAM_CONFIG"
fi

args=(--config "$CONFIG" --plugins "$PLUGIN" --disable-default-rulesets --excludes '**/build/**')

case "${1:-}" in
  "") exit 0 ;;
  --all) args+=(--input .) ;;
  --baseline) args+=(--input . --create-baseline --baseline "$BASELINE") ;;
  *) args+=(--input "$(IFS=,; echo "$*")") ;;
esac

if [[ "$1" != "--baseline" && -f "$BASELINE" ]]; then
  args+=(--baseline "$BASELINE")
fi

status=0
"$DETEKT" "${args[@]}" || status=$?

# Exit code 2 means findings. Any other failure must still fail.
if [[ "$status" == 2 && "${TEST_TAGS_WARN:-0}" == 1 ]]; then
  echo "Test tag findings above are warnings for now."
  exit 0
fi
exit "$status"
