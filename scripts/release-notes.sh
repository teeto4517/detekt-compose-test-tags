#!/usr/bin/env bash
# Prints the changelog section for a tag such as v0.1.0.
# Fails if the tag does not match the version in the build, setup script, README and changelog.
set -euo pipefail
cd "$(dirname "$0")/.."
version="${1#v}"

require() {
  grep -qF -- "$2" "$1" || { echo "$1 is not updated for version $version" >&2; exit 1; }
}
require build.gradle.kts "version = \"$version\""
require hook/scripts/setup-test-tags.sh "TEST_TAGS_VERSION:-$version}"
require README.md "detekt-compose-test-tags-$version.jar"

notes="$(awk -v heading="## $version" '$0 == heading { on = 1; next } /^## / { on = 0 } on' CHANGELOG.md)"
[[ -n "$notes" ]] || { echo "CHANGELOG.md has no section for $version" >&2; exit 1; }
echo "$notes"
