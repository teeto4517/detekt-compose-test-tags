# detekt-compose-test-tags

[![CI](https://github.com/teeto4517/detekt-compose-test-tags/actions/workflows/ci.yml/badge.svg)](https://github.com/teeto4517/detekt-compose-test-tags/actions/workflows/ci.yml)

A [detekt](https://detekt.dev) rule that reports interactive Compose elements with no test tag, before the code is merged.

UI tests break when elements have no stable identifier. This catches the gap in the pull request, not in the nightly run.

```
LoginScreen.kt:42: Button has no test tag. Add Modifier.testTag("screen_element_action"),
or explain the exception with: // no-test-tag: <reason>
```

Works with Jetpack Compose and Compose Multiplatform. Built for detekt 1.23.8. detekt 2 is not supported yet.

## What it reports

- Buttons, text fields, checkboxes, switches, sliders, chips, tabs and similar Material components
- Any composable made interactive with `clickable`, `combinedClickable`, `toggleable`, `triStateToggleable` or `selectable`
- Cards and surfaces that have an `onClick`
- Your own components, once you list them in the config

It skips previews, files that do not import Compose, and elements whose modifier comes from a function parameter, and controls with `onClick = null`.

## Use it with the detekt Gradle plugin

Download the jar from the [Releases page](https://github.com/teeto4517/detekt-compose-test-tags/releases), then:

```kotlin
dependencies {
    detektPlugins(files("tools/detekt-compose-test-tags-0.1.0.jar"))
}
```

Add this to your detekt config:

```yaml
config:
  excludes: 'test-tags,test-tags>.*'

test-tags:
  MissingTestTag:
    active: true
    excludes: ['**/*Test/**', '**/test/**']
    additionalComponents: ['AppButton', 'AppInputText']
```

## Use it as a pre-commit hook

No Node needed. You need a JDK (17 or 21), `curl` and `unzip`.

1. Copy the contents of `hook/` into your repo root and add `.tools/` to `.gitignore`.
2. Run `scripts/setup-test-tags.sh`.
3. Run `scripts/check-test-tags.sh --baseline` and commit the result, so existing gaps do not block anyone.
4. Run `git config core.hooksPath .githooks`. This replaces any hooks you keep in `.git/hooks`.

If you use Lefthook, keep `lefthook.yml`, delete `.githooks` and run `lefthook install` for step 4.

Hooks can be skipped, so run `scripts/check-test-tags.sh --all` in CI too. Set `TEST_TAGS_WARN=1` to print findings without failing.

## Settings for each team

Each team can add its own components, ignore some, use its own tag helper, or enforce a tag name pattern in `config/detekt/test-tags-team.yml`. The shared `test-tags.yml` stays the same everywhere. See [the options](docs/rule.md#options).

## Documentation

- [Rule reference](docs/rule.md): what is reported, options and limits
- [Adding it to an existing app](docs/adoption.md): baseline, warning mode and naming tags
- [Running in CI](docs/ci.md): setup, exit codes and troubleshooting

To exempt one element, give a reason on the same line or the line above:

```kotlin
// no-test-tag: decorative, covered by the parent row
```

## Appium and UiAutomator

Compose tags show up as resource IDs only if this is set near the root of each window, dialogs included:

```kotlin
Modifier.semantics { testTagsAsResourceId = true }
```

## Limits

- It reads syntax only. If it cannot tell where a modifier comes from, it stays silent.
- It does not check that tags are unique. Names are checked only if you set a pattern, and only for plain strings.
- The baseline matches on file name and element text, so editing an old untagged element makes it show up again.

## Related

[VKompose](https://github.com/VKCOM/vkompose) takes a different route: a compiler plugin that generates tags for you. Use this rule if you want tags chosen by people and visible in the source.

## License

Apache 2.0. Copyright 2026 the detekt-compose-test-tags authors.
