# Changelog

All notable changes to this project are documented in this file.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project
uses [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [0.1.8] - 2026-12-29

### Added

- Holding the right half of the video plays it at 2× until the finger lifts, then goes back to
  the speed from before. The remembered speed does not change.
- *Autoplay* switch, in the player's settings and in *Settings > Player*: when off, the player
  stops at the end of each video instead of starting the next one in the queue. On by default.
- In the feed, swiping a video to the left or to the right downloads it. The row vibrates and
  changes colour once the swipe is long enough, then slides back. Live videos do not move.

### Changed

- Pausing a video hides the player's controls, to see the picture alone. A tap shows them again
  for a few seconds. The controls no longer hide while the seek bar is being dragged.

### Fixed

- In full screen the video area extends under the camera cutout instead of leaving a bar beside
  it; the controls stay clear of the camera.

## [0.1.7] - 2026-12-28

### Changed

- In the player's settings, quality, speed, audio language, subtitles and default subtitle
  language are drop-down lists, each showing its current value, instead of one long list.

## [0.1.6] - 2026-12-28

### Added

- Downloads: *Download* in a video's menu and in the player's details panel saves the video on
  the device, to watch it in the app without a connection. *Library > Downloads*, below
  *History*, lists them with their size and the total space they use, and deletes them. An
  interrupted download goes on by itself where it stopped (ADR 0019, database schema 4).
- Setting *Maximum quality of downloads*: 720p by default.

### Changed

- Settings with several values (theme, feed history, background refresh, qualities, speed,
  subtitle language) open a drop-down list under their row instead of a dialog.

### Fixed

- The screen no longer turns off while a video plays or loads in the player or in the
  picture-in-picture window. Paused, it turns off after the device's usual delay.
- The app no longer crashes after many pauses or seeks within a minute in a video that is not
  exactly 16:9 ("Too many PiP aspect ratio change requests"). Each one changed the shape of the
  picture-in-picture window twice, and Android refuses more than 60 changes per minute.

## [0.1.5] - 2026-12-23

### Changed

- Subtitles are downloaded only when they are shown. Every subtitle file of a video used to be
  downloaded before playback could start: videos with many languages start faster, and YouTube
  gets fewer requests (ADR 0018).
- The feed reads only the videos it shows, thanks to an index on their date (database schema 3).
- Channels and YouTube playlists closed less than five minutes ago open again without loading.
- Leaving a screen, or typing another search, stops its requests to YouTube.
- YouTube requests that fail in passing (dropped connection, server error) are tried again,
  twice at most; never after a 429.

### Fixed

- Playback resumes by itself, at the same position, when the network comes back within ten
  minutes, or when the device switches network (Wi-Fi to mobile data, VPN). *Retry* used to
  reuse the stream URLs that YouTube had just refused.
- The play button works after a playback failure (it tries again) and at the end of a video (it
  starts over); the mini player says when playback failed.
- An unreachable subtitle file no longer prevents the video from playing.
- The subtitles menu tells automatic captions and translations apart from written subtitles.
- A feed refresh without connection stops at once and says so, instead of trying every
  subscription, and the next one is no longer skipped for 15 minutes. In the background, it is
  tried again rather than put off to the next period.
- Several 429 answers to simultaneous requests count as one: the pause that follows is no longer
  longer than intended, nor cut short by the answer to an earlier request.
- Unsubscribing also deletes the channel's videos that nothing else uses.

## [0.1.4] - 2026-12-19

### Added

- *YouTube check* (Settings > Privacy, or the snackbar shown when YouTube rate limits the app):
  prove in a web view that you are not a robot, as in a browser; SimplePipe then sends the
  resulting cookies with its YouTube requests (ADR 0017).

### Changed

- Fewer requests to YouTube, to avoid HTTP 429 errors: visitor identities are reused for six
  hours instead of being requested twice per video; the feed refresh skips subscriptions
  refreshed less than 15 minutes ago, spaces its requests, caps full refreshes at 20 per run
  and spreads them over time.
- After a 429, the feed refresh stops instead of going on with the other subscriptions, no
  refresh starts during the pause that follows (2 minutes, doubling up to an hour), and the
  background refresh is retried later.

## [0.1.3] - 2026-12-19

### Added

- *Share* and *Open in browser* for videos (menu of every list, player), channels and
  YouTube playlists (top bar). The browser is the default one, not the YouTube app.
- SimplePipe opens YouTube links: shared to it from any app (*Share > SimplePipe*), opened
  with it (Android 12+: *App info > Open by default > Add links*), pasted in the search field,
  or tapped in a description or a comment. Videos start at the link's time (`t=`), channels
  and playlists open their screen (ADR 0016).
- The player's details show *Share*, *Browser* and *Save* (add to a playlist) under the
  uploader; a playback error offers to open the video in the browser.
- After a crash, the next start offers to share the crash report (app and Android versions,
  device, stack trace). It stays on the device; nothing is sent automatically.

### Fixed

- An unexpected YouTube response no longer crashes the app or stops the whole feed refresh:
  it is reported like any other reading failure, with *Retry*.
- A malformed link in a description or a comment no longer crashes the player.

## [0.1.2] - 2026-12-16

### Added

- Comments can be sorted by YouTube's "Top" order or newest first (ADR 0015).
- Channel pages show which videos were watched, and how far started ones were played.
- Double tap on the right of the video to go forward 10 seconds, on the left to go back;
  repeated double taps add up.
- The speed and a fixed quality chosen in the player are kept for the next videos and after a
  restart; both can also be set in *Settings > Player*.
- A button to fill the screen with the video (cropped) or fit it back.
- Ambient mode: a glow in the video's colors around it when it does not fill its area, and
  under it in portrait. On by default; *Settings > Player* turns it off.

## [0.1.1] - 2026-12-15

### Added

- A default subtitle language, in *Settings > Player* and in the player's settings sheet
  (none by default). Subtitles in that language show on every video; a video without them
  gets YouTube's automatic translation of its captions (ADR 0014).

### Changed

- Documentation: README features, roadmap (0.1.0 and next candidates), ADRs 0009 and 0010
  point to ADR 0014.

## [0.1.0] - 2026-12-15

### Added

- A fullscreen button in the player, next to the seek bar, which turns the screen to
  landscape and back, like NewPipe. With auto-rotate on, turning the device afterwards
  enters or leaves fullscreen again.
- A "Show Shorts" setting in the feed section of the settings (on by default).

### Changed

- The feed's watched filter (unwatched, all, watched) is an eye icon in the top bar, crossed
  out while only unwatched videos are shown. The Shorts chip left the feed for the
  settings; group chips appear only when groups exist.
- The bottom bar shows icons only and is 56 dp high (ADR 0013).
- ViewModels belong to their screen in the back stack and are cleared when it is closed,
  instead of living as long as the activity (ADR 0013).
- Thumbnail caches have explicit bounds: 25 % of the app's memory and 256 MB on disk.

### Fixed

- The previous screen showed through transparent areas of the settings (around section
  titles such as About) during the back gesture.

## [0.1.0-alpha.3] - 2026-12-15

### Fixed

- The player showed only the thumbnail while the sound played: the video surface appeared
  once the video size was known, but the player only learns that size by rendering a frame to
  a surface. The surface is now always there, covered by the thumbnail until the first frame.

## [0.1.0-alpha.2] - 2026-12-15

### Fixed

- Video durations were black on black in the dark theme.
- Media requests rewritten from GET to POST now send their `Content-Length`.

### Changed

- Playback errors say what happened and show the technical reason (error code and causes),
  selectable and copyable for bug reports; the full stack trace goes to logcat. Playback
  still fails on some devices: this report is meant to find out why.
- The app's R8 rules repeat NewPipe Extractor's (Rhino, time-ago patterns), and CI checks
  that the release R8 configuration keeps them.
- Swiping the video down minimizes the player and returns to the previous screen.
- The search field replaces the app bar on the search screen, with its back button.

## [0.1.0-alpha.1] - 2026-12-15

### Added

- First Baseline Profile, generated by the Performance workflow and shipped with release
  builds (PERFORMANCE.md).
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
