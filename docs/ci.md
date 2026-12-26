# Running in CI

Git hooks can be skipped, so CI is the real gate.

The check needs JDK 17 or 21, `curl` and `unzip`.

## GitHub Actions

```yaml
name: Test tags
on: pull_request

jobs:
  test-tags:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v7
      - uses: actions/setup-java@v6
        with:
          distribution: temurin
          java-version: 17
      - run: scripts/setup-test-tags.sh
      - run: scripts/check-test-tags.sh --all
```

## Any other CI

```
scripts/setup-test-tags.sh
scripts/check-test-tags.sh --all
```

Cache `.tools/` to avoid downloading detekt on every run.

## Exit codes

| Code | Meaning |
|---|---|
| 0 | No new findings, or warning mode is on |
| 2 | Findings |
| Other | Setup or configuration problem |

## Troubleshooting

| Problem | Fix |
|---|---|
| `Test tag check is not set up` | Run `scripts/setup-test-tags.sh` |
| No findings on a file you know is wrong | Check the file imports `androidx.compose`, and list your own components in `additionalComponents` in `test-tags-team.yml` |
| Findings in test code | Add the source set to `excludes` in the config |
| The hook does not run | Check `git config core.hooksPath` prints `.githooks` |
