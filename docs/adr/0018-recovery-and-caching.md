# ADR 0018: Recovery and caching

- Status: accepted
- Date: 2026-12-23

## Context

A review of the network, playback and database code after 0.1.4 looked for avoidable requests,
failures that end with an error message although trying again would work, and slow queries.

- **Subtitles.** Each subtitle file is a `ProgressiveMediaSource` merged with the video
  (ADR 0009). Media3 prepares every merged source before playback starts, and preparing such a
  source downloads it. A video with 30 subtitle languages thus made 30 requests to YouTube
  before its first frame, subtitles shown or not, and one failing file failed the playback.
- **Refused stream URLs.** The URLs are tied to the IP address that extracted them. After a
  change of network YouTube answers 403; the player then extracted the video again, but got the
  same URLs back from the five-minute cache (ADR 0012), and gave up.
- **Lost connection.** The player stopped with an error after Media3's three attempts, and
  nothing resumed it. In the mini player, the play button had no effect in that state.
- **Requests** were sent once. A server error (5xx) was reported as a page SimplePipe cannot
  read. Leaving a screen did not stop its requests.
- **Feed refresh.** Without connection, every subscription was tried, one by one, then skipped
  for the next 15 minutes as "refreshed recently" (ADR 0017), even once back online.
- **Feed query.** It read and sorted every feed video at each change, to show 60 of them.

## Decision

- **Subtitles on demand**: the sources declare their only track up front and load it once it is
  selected, as `DefaultMediaSourceFactory` does. That factory cannot be used, since the DASH
  sources are built from a manifest object, and Media3 1.11 keeps the option package-private
  (`enableLazyLoadingWithSingleTrack`). `LazySingleTrack.kt` therefore sits in Media3's package;
  a renamed method would break the build, not the app. `SubtitleSourcesTest` checks that
  preparing requests nothing.
- **`PlaybackRecovery`** listens to playback errors. Each one drops the video from the
  extraction cache (`YouTubeRepository.forgetVideo`), so that any retry gets new URLs. Then:
  - refused URLs (403, 410): prepare again at once, twice per five minutes at most;
  - network failures: wait for a network, for ten minutes at most (as long as Media3 keeps the
    service in the foreground), then prepare again after 1, 3 and 10 seconds. Playing again
    resets the count;
  - other failures are left to the user.
- **Retries in `OkHttpDownloader`**: I/O failures and 5xx answers are tried twice more, after
  about 0.5 and 1 second. Every request only reads, so POSTs can be repeated. Not tried again:
  429 (it would prolong the block), an unresolved host (offline), a timeout (the user has waited
  long enough). A lasting 5xx is reported as a network error.
- **Cancellation**: extraction runs in `runInterruptible`; a cancelled caller interrupts its
  requests. Results shared through the cache still complete, for the other callers.
- **`SharedCache`**: channels and playlists are cached like videos, for five minutes in eight
  entries each.
- **`YouTubeSession`**: an answer only counts against the block that was in force when its
  request started. Search suggestions, served by another host, no longer end a block.
- **Feed refresh** stops after three connection failures in a row (`RefreshReport.offline`);
  such failures do not count as an attempt, and the worker asks to be retried.
- **Schema 3** adds an index on `videos.upload_date`, and the feed query is written so that
  SQLite walks it and stops at the 60th match.

## Consequences

- Measured on a synthetic feed of 30,000 videos (200 subscriptions), desktop SQLite 3.55: the
  feed query takes 0.1 ms instead of 9.7 ms, and 1.2 ms instead of 1.9 ms for a group of ten
  subscriptions. Not measured on a device.
- Showing subtitles during playback takes one download first, so they appear a moment later.
- A channel opened again within five minutes may miss a video published meanwhile.
- Recovery after a change of network cannot be tested in CI: it needs a real device.
- Videos left behind by past unsubscriptions stay in the database.
