# ADR 0008: Playback sources

- Status: accepted
- Date: 2026-12-14

## Context

Phase 5 adds the player (Media3). NewPipe Extractor v0.27.1 reads YouTube's stream URLs with
the visionOS client, which needs no proof-of-origin token but returns no muxed file above
360p and no DASH manifest for regular videos: only separate audio and video files
("adaptive formats") and an HLS playlist. Those URLs are signed and expire after a few hours.

NewPipe writes one DASH manifest per stream and merges one video and one audio source
itself. Quality and language are then chosen by NewPipe, not by the player, and switching
rebuilds the source.

## Decision

- `YouTubeRepository.video(url)` also returns a `Playback`: one `PlaybackSource` and the
  subtitle tracks. Extractor types stay internal to `core:extractor`.
- **Regular videos: one DASH manifest written by SimplePipe** (`DashManifestWriter`) from the
  adaptive streams that are plain files (`SegmentBase` with the index and initialization byte
  ranges YouTube gives). Video representations are grouped by container, audio ones by
  container and audio track, each set with its language, DASH role and label. Media3 then
  does what it does best: adaptive bitrate, codec support checks, quality and language
  choice through track selection, and loading no video while the app plays in the
  background. Generating the manifest needs no request.
- DRC audio variants are left out (the player normalizes loudness itself if needed).
- **Fallbacks**, in order: YouTube's HLS playlist (videos still being processed, whose
  streams are served by sequence and would need one request each to be described; ended live
  streams), then the best muxed file.
- **Live streams** play from their HLS playlist; they have no subtitles.
- **Subtitles** are YouTube's TTML tracks, side-loaded by the player.
- **Media requests** go through `YouTubeStreamingInterceptor`, installed as an OkHttp network
  interceptor in the player's client. It mirrors NewPipe's `YoutubeHttpDataSource`: POST
  with body `x\0`, the extracting client's user agent, and a request number `rn` on stream
  requests. The `Range` header is kept, as NewPipe does for these sources.
- Expired URLs are the player's concern: it extracts the video again when a source fails
  with HTTP 403 or when resuming an item extracted long ago.

## Consequences

- Quality and audio language menus list Media3's tracks; there is no stream list to keep in
  sync with the player.
- The manifest format is SimplePipe's own and is covered by unit tests, including YouTube
  responses recorded by NewPipe Extractor (regular, multi-language and live videos).
- Videos served only by sequence (OTF) lose the quality choice of the DASH path until the
  manifest writer supports `SegmentTemplate`, which would cost a request per stream.
