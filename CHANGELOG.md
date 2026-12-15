# Changelog

All notable changes to this project are documented in this file.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project
uses [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Added

- Color theme in the logo's red (light and dark), generated with Material Color Utilities
  (`docs/brand/color-scheme.mjs`). Dynamic colors are now off by default and stay
  available in the settings.
- Video details panel in the player (ADR 0012): view and like counts, uploader with
  avatar and subscribers, expandable description with working links (timestamps seek the
  player), and tabs for the queue, related videos and comments. Comments load on demand,
  with pinned, hearted, edited and uploader markers, and replies shown per comment.
- Opening a video extracts it once for both the player and the details panel (a
  five-minute in-memory cache of video details).
- NewPipe backup import reads NewPipe's settings (`preferences.json`) and offers to apply
  those SimplePipe has: theme, resolutions, watch and search history, resume playback,
  background playback and picture-in-picture (ADR 0003).
- Media disk cache (512 MB, least recently used first): seeking back, replaying and
  resuming a video reuse the bytes already loaded, even after its stream URLs expired.
  Live streams are not cached. Not a download: nothing plays offline.
- Compose UI tests on Robolectric, run with the unit tests in CI (no emulator): settings
  dialogs and switch rows, feed empty states, filters and watched toggle, video row
  accessibility (ADR 0004).
- Release engineering (ADR 0011):
  - Baseline Profile generator and startup/frame benchmarks (`:baselineprofile`), run by
    the manual Performance workflow on a Gradle managed emulator;
  - a manual Reproducibility workflow that builds the release twice and compares the
    bytes;
  - F-Droid/IzzyOnDroid store metadata in English and French (`fastlane/`).
- New logo (decision D9): a white play sign cut by a diagonal slash on a red gradient,
  with adaptive and themed (monochrome) launcher icons. Sources in `docs/brand/`.
- Subtitles in the player: YouTube's written subtitles and automatic captions, chosen in
  the playback settings; the chosen language carries over to the next videos. Their size
  follows the system caption preferences.
- Accessibility: TalkBack announces the watched state and progress of videos, the action
  of every tappable row (play, open channel, open player, show controls), and the playback
  position as "1:23 of 10:00". Settings use switch, radio and heading semantics.
- Settings (`feature:settings`, `core:data`, ADR 0010), stored with Preferences DataStore:
  - Appearance: theme (system, light, dark) and dynamic colors.
  - Feed: how far back the feed goes, background refresh interval (or off), Wi-Fi only.
  - Player: maximum automatic quality on mobile data (720p by default) and on Wi-Fi,
    background playback, automatic picture-in-picture, resume playback.
  - Privacy: watch history and search history on or off, clearing either.
  - About: version, licence, source code, NewPipe attribution.
- Player (`feature:player`).
  - Tapping a video in any list plays it, with the rest of that list as the queue.
  - "Play next" and "Add to queue" in every video menu.
  - Player screen with controls, seek bar and queue. It goes full screen in landscape and
    shrinks to picture-in-picture when leaving the app while playing.
  - Quality (automatic or a fixed height), audio language and speed choices.
  - A mini player above the navigation bar.
  - Away from the player screen, playback continues with audio only and no video download.
- Playback service (`core:player`, ADR 0009): Media3 `MediaSessionService` with ExoPlayer,
  background playback with notification and system media controls, a queue whose videos are
  extracted only when about to play, automatic re-extraction of expired streams, watch
  history, resume positions, and videos played to the end marked as watched (`core:data`).
- Playback sources (`core:extractor`, ADR 0008): a DASH manifest written from YouTube's
  adaptive streams (every quality, every audio language), HLS for live streams and as a
  fallback, TTML subtitles, and an OkHttp interceptor that sends media requests the way
  YouTube's clients do.
- Library tab (`feature:library`): local playlists (create, rename, delete; reorder and remove
  videos from their menu), playlists saved from YouTube, and the watch history (remove a
  video, clear all). Watched state can be toggled from playlists and history.
- Search screen (`feature:search`): YouTube search from the top bar, suggestions from past
  queries and from YouTube, filters (all, videos, channels, playlists), "did you mean",
  results loaded page by page.
- Channel screen (`feature:channel`): banner, avatar, subscribers, description, subscribe
  and unsubscribe (subscribing refreshes the feed), videos page by page. Subscriptions and
  the feed's video menu open it.
- YouTube playlist screen (`feature:playlist`): header, videos page by page, saving to the
  library.
- "Add to playlist" from any video's menu, with creation of a new playlist (`core:ui`).
- Library and search data (`core:data`, ADR 0007): local playlists (create, rename, add,
  move, remove, delete), bookmarked YouTube playlists, watch history with repeat counts,
  search with a local history of queries. YouTube playlists can be read (`core:extractor`).
- Feed screen (`feature:feed`): unwatched / all / watched filter, subscription groups, Shorts
  toggle, pull to refresh with progress, mark as watched from the list, thumbnails with Coil.
- Subscriptions screen (`feature:subscriptions`): channel list with refresh errors,
  unsubscribe with confirmation, import and export of NewPipe backups and subscriptions JSON
  through the system file picker; an import starts a feed refresh.
- Subscription feed (`core:data`, database schema 2): full refreshes from the channel's Videos
  tab back to 180 days, quick refreshes from RSS, merged without losing durations or exact
  dates, per-subscription errors, filters by group, watched state and Shorts, pruning of old
  feed videos (ADR 0006).
- Background feed refresh every 6 hours with WorkManager, on network and when the battery is
  not low.
- YouTube access (`core:extractor`, NewPipe Extractor v0.27.1): search with filters and
  suggestions, channel header and Videos tab, channel RSS feed, video details, pagination,
  and errors with an explainable reason (ADR 0005).
- NewPipe import and export (`core:backup`): backup zip from any NewPipe database schema
  (1 to 9) and subscriptions JSON, merged idempotently, YouTube items only; export to both
  formats, restorable in NewPipe (ADR 0003).
- Local database (`core:database`, Room, schema 1): subscriptions and groups, videos,
  explicit watched state and resume position, watch history, local and bookmarked playlists,
  search history.
- Project foundation: Gradle version catalog and convention plugins, `app` and
  `core:designsystem` modules.
- Application shell in Jetpack Compose: Material 3 theme with dynamic color, navigation bar
  (Feed, Subscriptions, Library) and Settings, built on Navigation 3.
- Dependency injection with Koin.
- Placeholder adaptive launcher icon with monochrome layer.
- English and French strings.
- CI on GitHub Actions, pull requests only (formatting, unit tests, lint, debug and release
  builds, APK size), tuned for cost (ADR 0004),
  and monthly grouped Dependabot updates.
- Release workflow: pushing a `vX.Y.Z` tag publishes a GitHub release with a signed APK,
  ready for Obtainium. Version code derived from a single `simplepipe.versionName`.
