---
title: Home page
---

# Home page

The catalog opens on a home page that gives an overview of every component in the library. You can come back to it at
any time with the **Home** entry at the top of the sidebar, or by clicking the logo.

![Home](../assets/home.png)

## What the home page shows

1. The content of an optional `CSTORIES.md` file, rendered as Markdown (see below).
2. The list of components, organized in sections that follow the sidebar tree. Each group of stories (the level right
   above the stories, for example `Buttons`) becomes a card showing:
    - the name of the group;
    - a summary, taken from the first paragraph of the documentation of the referenced component;
    - the number of stories in the group.

Clicking a card opens the first story of the group. The sidebar search field also filters the home page.

:::tip
Write a short first paragraph in the KDoc of your `@CStoryComponent` functions: it is the summary shown on the home
page. See [Document a component](/guides/component-documentation).
:::

## Add an introduction with `CSTORIES.md`

Create a `CSTORIES.md` file at the root of the module that applies `dev.cstories.gradle` (next to its
`build.gradle.kts`):

```text
lib/stories/
├── build.gradle.kts
├── CSTORIES.md
└── src/
```

Its content is displayed at the top of the home page. It supports headings, bulleted and numbered lists, tables, bold,
italics, inline code, fenced code blocks (with a copy button), links (`[label](https://…)` or `<https://…>`) and
blockquotes, including GitHub alerts:

```markdown
> [!WARNING]
> `DemoButton(enabled = …)` is deprecated, use `DemoButton(state = …)`.
```

The five GitHub alert types are supported: `[!NOTE]`, `[!TIP]`, `[!IMPORTANT]`, `[!WARNING]` and `[!CAUTION]`. Each
one is displayed with its own icon and color.

```markdown
# CStories design system

The CStories design system gathers the Compose components shared by our applications.

## Conventions

- Components are stateless: hoist their state in the caller.
- Every component accepts a `modifier` parameter.
```

The file is optional: without it, the home page only shows the list of components. The file name is fixed and is read
when the catalog is built, so editing it is picked up by the next build, including in watch mode.

## Show the library version

The sidebar shows `<project> - vX.Y.Z` under the logo, where `<project>` is the name of the root Gradle project. The
version is the `version` property read from the first of these files that declares a non-blank value (other than
`unspecified`):

1. the `gradle.properties` of the module that applies `dev.cstories.gradle`;
2. the `gradle.properties` at the root of the build.

```properties
version=1.4.0
```

Other files (for example in intermediate directories) are not read. Without any version, nothing is displayed.

## Show the release notes

Create a `CHANGELOG.md` file at the root of the module that applies `dev.cstories.gradle`, next to `CSTORIES.md`. A
**Release notes** button then appears next to the library version in the sidebar: clicking it opens the release notes
in a dialog.

Each level-1 heading (`# `) starts a version, from the most recent to the oldest. Use level-2 or level-3 headings
inside a version:

```markdown
# 1.4.0

### Added

- `DemoChip` component.

# 1.3.0

### Fixed

- `DemoButton` keeps its width while loading.
```

The version whose heading matches the library version (ignoring a `v` prefix and Keep a Changelog brackets, for example
`# [1.4.0] - 2026-12-01`) is highlighted with a **Current** badge. Text before the first heading is shown at the top of
the dialog. Headings inside fenced code blocks are ignored. Release notes support the same Markdown as `CSTORIES.md`,
including links and GitHub alerts.

The file is optional: without it, no button is displayed. Like `CSTORIES.md`, its name and location are fixed (a
`CHANGELOG.md` at the root of the build is not read), and it is read when the catalog is built.
