# Contributing

False positives matter most here. If the rule reports something it should not, open an issue with the smallest snippet that shows it.

To change the rule:

1. Add a failing test in `MissingTestTagTest.kt` or `TestTagNameTest.kt`.
2. Fix the rule in `MissingTestTag.kt` or `TestTagName.kt`.
3. Run `./gradlew build`.

When the rule cannot be sure, it should stay silent.

## Releasing

1. Set the new version in `build.gradle.kts`, `hook/scripts/setup-test-tags.sh` and `README.md`, and add its section to `CHANGELOG.md`.
2. Run `scripts/release-notes.sh v<version>` to check they agree.
3. Merge to `main`, then push the tag `v<version>`. GitHub Actions tests it and publishes the jar.

By contributing you agree that your work is released under the Apache 2.0 license.
