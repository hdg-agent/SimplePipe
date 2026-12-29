# ADR 0010: Settings

- Status: accepted
- Date: 2026-12-15

## Context

Phase 6 adds the settings screen. SimplePipe has far fewer settings than NewPipe: one
service, no downloads (decision D7: none; reversed by ADR 0019), no trending or kiosk pages.
Settings are read at startup (theme), by background work (feed refresh), by the playback service and by
the repositories (history, searches).

## Decision

- **Storage: Preferences DataStore**, one file (`settings.preferences_pb`), wrapped by
  `SettingsRepository` in `core:data`. It exposes a `Flow<Settings>` (an immutable data
  class with the defaults) and typed setters. `SharedPreferences` is not used: its
  synchronous API blocks the main thread and its change listener is not a flow. Proto
  DataStore would add a schema and a code generator for a dozen flat values.
- **Defensive reading**: unknown enum names, out-of-range numbers and an unreadable file
  fall back to the defaults, so that removing or renaming a choice never breaks reading.
  A height limit stores 0 for "no limit", distinct from "never set" (the default).
- **Consumers read settings where they act**, without global state:
  - Repositories take small `suspend () -> T` providers (feed horizon, record history,
    remember searches, resume playback), wired in `dataModule`. They read the value at
    the moment they need it, so a change applies at once, and tests pass constants.
  - `FeedViewModel` combines the "show Shorts" setting with the filter chosen on screen
    (watched state, group), so a change applies to the open feed at once.
  - `FeedRefreshScheduler.follow(settings)` keeps the WorkManager schedule in line with
    the interval and Wi-Fi-only choice, or cancels it when refresh is off.
  - The playback service caps the automatic video quality by network type (metered or
    not, from `ConnectivityManager`). A quality fixed by the user in the player stays
    fixed. When background playback is off, it pauses once the app is no longer visible
    (`ProcessLifecycleOwner`, so picture-in-picture still counts as visible).
  - The playback service applies the subtitle language as the preferred text language
    and adds a translated track when a video lacks it (ADR 0014).
  - The playback service restores the last speed and fixed quality, and saves new ones
    (ADR 0015); the player reads the ambient mode switch.
  - `MainActivity` applies the theme and dynamic colors. It draws nothing until the
    settings are read (a few milliseconds), rather than a frame in the wrong theme.
- **`feature:settings`**: one screen in sections (appearance, feed, player, privacy,
  about). Every change is stored immediately; there is no save button. Switch rows are
  toggleable as a whole with the switch role, settings with several values open a
  drop-down list anchored to their row (radio semantics, scrolled to the current value),
  and section titles are headings, for TalkBack. Dialogs are kept for confirmations.
  The player's settings sheet uses the same row (`ChoiceRow` and `SwitchRow` in `core:ui`).

## Consequences

- No settings migration is needed yet; NewPipe's `preferences.json` stays out of the
  import (ADR 0003). Mapping the few NewPipe settings that have an equivalent here can be
  added later on top of `SettingsRepository`.
- Clearing the watch history keeps watched states and resume positions, as in the
  library's history screen.
