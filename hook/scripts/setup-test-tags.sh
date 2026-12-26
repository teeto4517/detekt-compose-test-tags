#!/usr/bin/env bash
# Downloads the detekt CLI and the test tag rule into .tools/ (add that folder to .gitignore).
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

REPO="${TEST_TAGS_REPO:-teeto4517/detekt-compose-test-tags}"
RULE_VERSION="${TEST_TAGS_VERSION:-0.1.0}"
DETEKT_VERSION=1.23.8
GITHUB=https://github.com

mkdir -p .tools
if [[ ! -x ".tools/detekt-cli-$DETEKT_VERSION/bin/detekt-cli" ]]; then
  curl -fsSL -o .tools/detekt.zip \
    "$GITHUB/detekt/detekt/releases/download/v$DETEKT_VERSION/detekt-cli-$DETEKT_VERSION.zip"
  unzip -qo .tools/detekt.zip -d .tools
  rm .tools/detekt.zip
fi
curl -fsSL -o .tools/detekt-test-tags.jar \
  "$GITHUB/$REPO/releases/download/v$RULE_VERSION/detekt-compose-test-tags-$RULE_VERSION.jar"
echo "Test tag check is ready."
