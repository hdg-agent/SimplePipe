# ADR 0009: Playback service

- Status: accepted
- Date: 2026-12-14

## Context

Videos must keep playing with the screen off or the app in the background, be controllable
from the notification, headsets and the system, and remember where they were left. The
queue may hold a whole playlist, while stream URLs expire a few hours after extraction
(ADR 0008).

## Decision

- **`core:player` owns playback** in a Media3 `MediaSessionService` (`PlaybackService`)
  with one ExoPlayer. Media3 provides the media notification, foreground service handling,
  audio focus and system controls. Screens drive it through a `MediaController`
  (`PlayerConnection`); they never hold a player.
- **Queue entries carry the video, not its streams**: media id = video URL, metadata =
  title, uploader, thumbnail, duration (`VideoItem.toMediaItem`). A custom
  `MediaSource.Factory` wraps each entry in a `DeferredMediaSource`, which extracts the
  video when ExoPlayer prepares it. With ExoPlayer's lazy preparation (default), that only
  happens for the playing entry and the next one. A long queue costs nothing, and URLs are
  fresh when an entry starts.
- **Expired URLs**: a 403 from YouTube replaces the current entry by a fresh copy, which is
  extracted again, and resumes at the same position. This is done once per entry to avoid
  loops.
- **Network**: media requests use the app's OkHttp client, plus
  `YouTubeStreamingInterceptor` as a network interceptor. There is no disk cache yet.
- **Library**: `PlaybackTracker` listens to the player.
  - When a video starts, it records it in the history and seeks to its saved position.
  - It saves the position every 5 seconds while playing, on pause, and when moving to
    another video.
  - Less than 10 seconds left, or 95 % played, counts as finished: the video is marked
    watched and restarts from the beginning next time.
  - Positions under 5 seconds and live streams are not saved (`PlaybackRepository`).
- **Lifetime**: swiping the app away stops a paused player, while a playing one continues.
  Controllers from other apps get Media3's default access.

## Consequences

- The screens (`feature:player`) are built on `MediaController` and Media3's `PlayerSurface`,
  with their own Compose controls.
  - Quality sets equal minimum and maximum video heights, so the track selector keeps that
    height in whichever container offers it.
  - Audio language is a preferred language.
  - Off the player screen, the video track type is disabled, so DASH loads audio only.
- Lists start playback through `LocalVideoPlayback` (`core:ui`). It is an app-wide service
  provided once at the root, like `LocalUriHandler`, and allow-listed for the Compose lint
  rules. Feature screens do not depend on the player.
- Subtitles are extracted (ADR 0008) but not yet side-loaded: DASH sources built from a
  manifest object do not apply `MediaItem` subtitle configurations, so this needs a merging
  source. It is left to a later change.
