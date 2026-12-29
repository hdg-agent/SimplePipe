# ADR 0013: Navigation shell

- Status: accepted
- Date: 2026-12-15

## Context

The app shell (`SimplePipeApp`) owns the top bar, the bottom bar and the Navigation 3
`NavDisplay`. Device use of 0.1.0-alpha.3 showed three problems:

- Screens that need a top-bar action (the feed's watched filter) had to draw a second bar
  below the app's, which cost height on every screen.
- During the predictive back gesture from settings, parts of the previous screen showed
  through the transparent areas of the one leaving (between list items, around section
  titles).
- ViewModels keyed per destination (`channel:<url>`, `playlist:<url>`) lived in the
  activity's store and were never cleared: every channel or playlist opened stayed in memory
  until the activity finished.

## Decision

- **Top-bar actions slot**: `core:ui` provides `LocalTopBarActions`, held by the shell, and a
  `TopBarActions { ... }` composable. The visible screen registers its actions while it is
  composed and removes them when it leaves; the last one registered wins. Screens stay free
  of the shell's layout, and screens shown without the shell (tests, previews) register into
  a detached holder that draws nothing.
- **Opaque entries**: each `NavDisplay` entry is drawn on the theme background, so a screen
  that slides out during a back gesture covers the one below it.
- **Per-entry ViewModel stores**: `NavDisplay` uses
  `rememberSaveableStateHolderNavEntryDecorator()` and
  `rememberViewModelStoreNavEntryDecorator()` (`lifecycle-viewmodel-navigation3`). A
  ViewModel belongs to its back-stack entry and is cleared when the entry is popped.
- **Compact bottom bar**: icons only, 56 dp high, each with its label as content
  description and the Material 3 selection indicator, instead of `NavigationBar`'s 80 dp
  with labels.

## Consequences

- One top bar on every screen; the feed's filter moves into it as an eye icon with a menu.
- Leaving a channel or playlist frees its ViewModel and the extracted data it holds.
  Returning to it extracts it again, unless it was closed less than five minutes ago (ADR 0018).
- The labels of the bottom bar are no longer visible; TalkBack still reads them.
