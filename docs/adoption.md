# Adding the rule to an existing app

An existing app will have many untagged elements. This order avoids blocking the team on day one.

## 1. List your own components

Most apps wrap Material components. Until you list the wrappers, their call sites are not checked.

Find candidates:

```
grep -rhoE 'fun [A-Z][A-Za-z]*(Button|Input|Field|Checkbox|Switch|Chip|Tab)[A-Za-z]*' --include='*.kt' . | sort -u
```

Add the interactive ones to `additionalComponents` in `config/detekt/test-tags-team.yml`.

## 2. Scan and sample

```
scripts/check-test-tags.sh --all
```

Check about 30 findings by hand. If you see false alarms, adjust the config or open an issue.

No findings at all usually means a setup problem. Remove a tag from one button and run it again.

## 3. Accept the current gaps

```
scripts/check-test-tags.sh --baseline
```

Commit `config/detekt/test-tags-baseline.xml`. From now on only new gaps are reported.

The baseline matches on file name and element text, not line number. Moving code does not bring a finding back. Editing the element does, which is a good moment to tag it.

## 4. Warn first, then block

Set `TEST_TAGS_WARN=1` for a sprint so findings show without failing. Then remove it.

## 5. Pay down the baseline

Start with shared components such as dialogs and pickers. One fix there covers every screen that uses them. Regenerate the baseline as the number drops.

## Naming tags

A convention that works well is `screen_element_action`, for example `profile_form_save`. Names are not enforced until you set a [`TestTagName` pattern](rule.md#testtagname). Regenerate the baseline when you turn it on.

- Keep tags in one constants file so tests and code share them. Name the object `TestTags`, or list it in `tagObjects`, so its names are checked.
- Build list item tags from a stable key, not the position.
- Do not put personal data in a tag.
