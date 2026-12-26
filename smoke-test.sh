#!/usr/bin/env bash
# Runs the hook files against the detekt CLI in a throwaway repo.
# Usage: smoke-test.sh <path to detekt-cli> <path to rule jar>
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
DETEKT_CLI="$(realpath "$1")"
TEST_TAGS_JAR="$(realpath "$2")"
export DETEKT_CLI TEST_TAGS_JAR

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
cp -R "$here/hook/." "$work"
cp "$here"/samples/*.kt "$work"
cd "$work"
git init -q
git config user.email smoke@example.com
git config user.name smoke
git config core.hooksPath .githooks

expect() {
  local want="$1" label="$2" got=0
  shift 2
  "$@" >out.txt 2>&1 || got=$?
  if [[ "$got" != "$want" ]]; then
    echo "FAIL: $label (expected exit $want, got $got)"
    cat out.txt
    exit 1
  fi
  echo "ok: $label"
}

expect 0 "tagged file passes" scripts/check-test-tags.sh Tagged.kt
expect 2 "untagged file fails" scripts/check-test-tags.sh Untagged.kt
grep -q "has no test tag" out.txt || { echo "FAIL: message missing"; cat out.txt; exit 1; }
expect 0 "warning mode does not fail" env TEST_TAGS_WARN=1 scripts/check-test-tags.sh Untagged.kt
expect 2 "whole repo check fails" scripts/check-test-tags.sh --all

team=config/detekt/test-tags-team.yml
cp "$team" team.bak
printf "test-tags:\n  MissingTestTag:\n    ignoredComponents: ['Button']\n" >"$team"
expect 0 "team config overrides the shared config" scripts/check-test-tags.sh Untagged.kt
printf "test-tags:\n  TestTagName:\n    pattern: '[a-z]+(_[a-z]+){2,}'\n" >"$team"
expect 0 "matching tag name passes" scripts/check-test-tags.sh Tagged.kt
printf "test-tags:\n  TestTagName:\n    pattern: 'qa-.*'\n" >"$team"
expect 2 "tag name that breaks the pattern fails" scripts/check-test-tags.sh Tagged.kt
grep -q "does not match the pattern" out.txt || { echo "FAIL: name message missing"; cat out.txt; exit 1; }
printf "test-tags:\n  TestTagName:\n    pattern: '['\n" >"$team"
expect 1 "invalid pattern is a setup error" env TEST_TAGS_WARN=1 scripts/check-test-tags.sh Tagged.kt
rm "$team"
expect 2 "team config is optional" scripts/check-test-tags.sh Untagged.kt
mv team.bak "$team"

git add Tagged.kt
expect 0 "hook allows a tagged commit" git commit -m tagged
git add Untagged.kt
expect 1 "hook blocks an untagged commit" bash -c 'git commit -m untagged || exit 1'

expect 0 "baseline is created" scripts/check-test-tags.sh --baseline
expect 0 "baseline hides existing findings" scripts/check-test-tags.sh --all
