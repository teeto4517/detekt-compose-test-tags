# MissingTestTag

Reports interactive Compose elements that have no test tag.

## Reported

```kotlin
Button(onClick = onSave) { Text("Save") }

Row(modifier = Modifier.fillMaxWidth().clickable { onOpen() }) { }

// A content description is for screen readers. It is not a test tag.
IconButton(onClick = onClose, modifier = Modifier.semantics { contentDescription = "Close" }) { }

// A tag on the parent does not cover the child.
Column(modifier = Modifier.testTag("profile_form")) {
    Button(onClick = onSave) { Text("Save") }
}
```

## Not reported

```kotlin
Button(onClick = onSave, modifier = Modifier.testTag("profile_form_save")) { Text("Save") }

// The tag is set through semantics.
Button(onClick = onSave, modifier = Modifier.semantics { testTag = "profile_form_save" }) { }

// The component takes the tag as a parameter.
AppButton(onClick = onSave, testTag = "profile_form_save")

// The caller supplies the modifier, so the caller supplies the tag.
@Composable
fun AppButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Button(onClick = onClick, modifier = modifier) { }
}

// The control cannot be tapped. The parent row handles it.
RadioButton(selected = selected, onClick = null)

// no-test-tag: decorative, covered by the parent row
IconButton(onClick = {}) { }
```

Functions with an annotation whose name contains `Preview` are skipped. So are files with no `androidx.compose` import.

## Options

| Option | Default | Purpose |
|---|---|---|
| `components` | See below | Composables that always need a tag. Setting this replaces the default list. |
| `additionalComponents` | empty | Your own composables, added to `components`. |
| `clickableComponents` | `Card`, `ElevatedCard`, `OutlinedCard`, `Surface` | Composables that need a tag only when `onClick` or `onCheckedChange` is passed by name. Setting this replaces the default. |
| `ignoredComponents` | empty | Composables that are never reported. Wins over every other option. Elements inside them are still checked. |
| `interactiveModifiers` | `clickable`, `combinedClickable`, `toggleable`, `triStateToggleable`, `selectable` | Modifiers that make any composable interactive. |
| `tagNames` | `testTag` | Functions, properties or parameters that set a tag. Setting this replaces the default. |

Default `components`:

- Buttons: Button, TextButton, OutlinedButton, ElevatedButton, FilledTonalButton, SegmentedButton
- Icon buttons: IconButton, FilledIconButton, FilledTonalIconButton, OutlinedIconButton, and the IconToggleButton version of each
- Floating buttons: FloatingActionButton, SmallFloatingActionButton, LargeFloatingActionButton, ExtendedFloatingActionButton
- Text fields: TextField, OutlinedTextField, BasicTextField, SecureTextField, OutlinedSecureTextField, BasicSecureTextField
- Controls: Checkbox, TriStateCheckbox, Switch, RadioButton, Slider, RangeSlider
- Chips: FilterChip, AssistChip, InputChip, SuggestionChip, ElevatedFilterChip, ElevatedAssistChip, ElevatedSuggestionChip
- Navigation: Tab, LeadingIconTab, NavigationBarItem, NavigationRailItem, DropdownMenuItem

## Settings for each team

The hook and CI script read two files in `config/detekt/`:

- `test-tags.yml`: shared defaults, the same in every repo
- `test-tags-team.yml`: optional, and wins when both set the same option

```yaml
test-tags:
  MissingTestTag:
    additionalComponents: ['AppButton', 'AppInputText']
    ignoredComponents: ['Slider']
    tagNames: ['testTag', 'qaTag']
```

Lists are replaced, not merged, so keep `testTag` when you set `tagNames`.

With the detekt Gradle plugin, list the team file last:

```kotlin
detekt {
    config.setFrom("config/detekt/test-tags.yml", "config/detekt/test-tags-team.yml")
}
```

If several teams share one repo, use the Gradle plugin and give each module its own team file. The script applies one team file to the whole repo.

## Limits

- The rule reads syntax only, one file at a time. If it cannot tell where a modifier comes from, it stays silent.
- It checks that a tag exists, not whether it is unique. Names are checked by [TestTagName](#testtagname).
- A wrapper with a `modifier` parameter is not reported. List it in `additionalComponents` so its callers are checked.
- `onClick = null` is recognised only when passed as a named argument.

# TestTagName

Reports test tags that do not match your team's naming pattern. It is off until you set `pattern` in `test-tags-team.yml`:

```yaml
test-tags:
  TestTagName:
    pattern: '[a-z0-9]+(_[a-z0-9]+){2,}'
```

The whole tag must match. This example accepts `profile_form_save` and reports `SaveButton` and `profile_save`.

| Option | Default | Purpose |
|---|---|---|
| `pattern` | empty | Regular expression for the whole tag. Empty turns the rule off. |
| `tagNames` | `testTag` | Functions, properties or parameters that set a tag. Set separately from the `MissingTestTag` option. |
| `tagObjects` | `TestTags` | Objects that hold tag constants. Constants in objects nested inside them are checked too. |

It checks every tag, not only those on interactive elements. Previews are skipped.

Only plain strings are checked. A tag built from a template, such as `"row_$id"`, is skipped. So is a reference to a constant, unless the constant is declared in one of `tagObjects`.

To exempt a tag, use `@Suppress("TestTagName")` on the function or constant. The `no-test-tag` comment does not apply here.

With the Gradle plugin, also set `active: true` if you do not use the shared `test-tags.yml`.
