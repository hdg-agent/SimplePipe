# ADR 0016: Links, sharing and crash robustness

- Status: accepted
- Date: 2026-12-19

## Context

Requests after 0.1.2: *open in the browser* and *share*, and a more robust app with a smoother
user journey. Until now SimplePipe could not receive a YouTube link from another app, opened
every link of a description outside the app (often in the YouTube app), and let any runtime
exception thrown by NewPipe Extractor crash the app: when YouTube changes a response, the
extractor fails with a `NullPointerException` or an `IndexOutOfBoundsException` as often as
with a `ParsingException`.

## Decision

- **Link recognition** (`core:extractor`, `YouTubeLinks`): NewPipe Extractor's link handlers
  decide what a URL points to (video, channel, playlist), with every form YouTube uses. They
  only read the URL. The result carries the canonical URL that the database stores, so watched
  states and subscriptions match, and the start time of a video link (`t`, `start`, `#t=`).
  A shared message ("Look at this https://youtu.be/…") is searched for its first URL.
- **One router** (`app`, `LinkRouter`, provided to screens as `LocalLinkOpener`): a video
  plays, a channel or a playlist opens its screen. A video is read before it plays, so that the
  queue, the notification and the history get its title; `CachingYouTubeRepository` makes the
  player reuse that read. A failure shows a snackbar that offers the browser. A tapped link that
  is not YouTube's opens in the browser; a shared text that is not a YouTube link is refused,
  since the browser could hand it back to the app that shared it.
- **Incoming links**: `MainActivity` becomes `singleTask` and handles `ACTION_VIEW` (YouTube's
  hosts and paths, `youtu.be`) and `ACTION_SEND` (`text/plain`). SimplePipe cannot prove that it
  owns YouTube's domains, so Android 12+ opens these links in SimplePipe by default only after
  the user adds them (*App info > Open by default*); sharing works without it. An intent
  delivered again from the recent apps, or after a configuration change, is not reopened.
- **Start time**: `PlayerConnection.play` takes a start position. The queue entry records it,
  and `PlaybackTracker` then does not move to the saved position.
- **Sharing and browser** (`core:ui`, `ExternalLinks`): the share sheet leaves SimplePipe out.
  *Open in browser* targets the default browser explicitly (package visibility query in
  `core:ui`'s manifest): a plain `ACTION_VIEW` would give a YouTube link to the YouTube app or to
  SimplePipe itself. Without a default browser, the user chooses. A missing app shows a toast.
  The browser is also offered where SimplePipe fails: channel and playlist screens in any
  state, the playback error overlay.
- **Extractor failures**: any `RuntimeException` thrown while reading YouTube becomes
  `ExtractionException.Parsing`, with its cause; cancellation and JVM errors go through. Every
  screen and the feed refresh already handle `ExtractionException`.
- **Crash report** (`app`, `CrashReporter`): an uncaught exception writes one local report
  (versions, device, stack trace) before Android ends the process. The next start offers to
  share it, then forgets it. Nothing is sent anywhere; no crash-reporting library or service
  is added.

## Consequences

- Link support follows NewPipe Extractor's link handlers and updates with them.
- A real programming error inside an extractor call is now shown as "YouTube answered in a way
  SimplePipe does not understand" instead of crashing; its stack trace stays in the error's
  cause (playback overlay details, logcat).
- `singleTask` keeps one player and one back stack whatever opens the app; returning from a
  shared link goes back through SimplePipe's screens, not to the app that shared it.
