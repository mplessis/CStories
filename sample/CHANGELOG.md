# 1.0.0

> [!WARNING]
> `DemoButton(enabled = …)` is deprecated and will be removed in 2.0.0. Use `DemoButton(state = …)`.

### Added

- `DemoButton` with `Primary`, `Secondary` and `Ghost` variants. Each variant follows the design
  system colors, keeps
  a minimum touch target of 48 dp, and shows a pressed state on mouse, touch and keyboard
  interactions so long
  release notes stay readable when they wrap.
- Nested items wrap too: `Ghost` has no background and only shows its border on hover, which makes
  it a good fit
  for secondary actions placed next to a `Primary` button.
- `StatusTone` to pick colors from what a status means.
- Device previews stories in the `Runtime` collection.

> [!TIP]
> Browse the [CStories documentation](https://www.cstories.dev/docs/) to write your own stories.

# 0.2.0

### Changed

1. Components now accept a `modifier` as their first optional parameter, so callers can set padding,
   size or
   semantics without wrapping the component in an extra `Box`.
2. `DemoTextField` placeholder color now uses the muted text token.

### Fixed

- `DemoTextField` keeps its label visible when the value is empty.

# 0.1.0

### Added

- First components of the sample design system.
