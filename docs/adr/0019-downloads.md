# ADR 0019: Downloads

- Status: accepted
- Date: 2026-12-28
- Reverses decision D7 ("no downloads", 2026-12-14)

## Context

SimplePipe left downloads out to stay simple. Watching a video later without a connection turned
out to be needed, in the app: exporting files to other apps is not. The media cache (ADR 0009)
cannot do it: the system may clear it, and a video is only cached as far as it was played.

Two constraints come from YouTube: a request for a whole stream is served at about playback
speed, and stream URLs expire after a few hours and are refused from another IP address.

## Decision

- **Files** go to the app's private storage, `files/downloads/<video id>/`: `video`, `audio` (YouTube
  serves them apart) and `subtitles`. They need no permission, no other app sees them, the
  system never clears them, and uninstalling removes them. Nothing is muxed: the player merges
  the files, as it merges the streams.
- **State** is in a `downloads` table (schema 4): status, bytes, quality, error. The row is the
  truth: files without one are deleted when the app starts. The feed cleanup keeps the videos
  that have a download.
- **`DownloadWorker`** (WorkManager, `dataSync` foreground service) downloads the queue one
  video at a time, with a progress notification. It waits for a network, and WorkManager starts
  it again after a reboot or an interruption.
- **`RangeDownloader`** asks for ranges of 10 MB, from the size of the file on disk: this
  avoids the slowdown and makes every download resumable. Media3's `DownloadManager` was not
  chosen: it stores into a cache keyed by manifest, while the manifests here are generated and
  their URLs change at each extraction.
- **Resuming** extracts the video again, for new URLs. The `itag`, `xtags` and `lmt` of the
  stream are saved next to the file; if YouTube now offers another stream, that file starts
  over. Network failures are tried again three times in a row, then left to the *Retry* button.
- **One quality setting**, 720p by default, rather than a question at each download. For a given
  quality H.264 is preferred, then VP9, since the file cannot change codec on a device that
  decodes it badly. The original audio track is saved, not the dubs.
- **Subtitles** are saved in the default subtitle language (ADR 0014) if one is set. Failing to
  get them does not fail the download.
- **Swiping** a video of the feed to either side downloads it. The row slides back rather than
  being dismissed (so not Material's `SwipeToDismissBox`), and only the distance counts, not the
  speed: a download uses data. The state of the download is only read during a swipe, not for
  every row of the list. The video's menu keeps the action, for accessibility.
- **Playback** checks for a completed download first, whatever screen the video is started from,
  and then makes no request to YouTube for the media.
- **Space**: a download is refused if it would leave less than 100 MB free.

## Consequences

- Live streams, and videos YouTube only serves as HLS playlists, cannot be downloaded.
- A downloaded video has one quality, one audio track and at most one subtitle language.
  Changing the settings does not change the videos already downloaded.
- Downloads also run on mobile data: they are always asked for by the user.
- Thumbnails come from the image cache, and may be missing offline.
- Android 15 limits `dataSync` services to 6 hours a day in the background; WorkManager then
  stops the worker, which goes on later.
- Backups in NewPipe's format do not include downloads.
- The transfer from YouTube cannot be tested in CI: it needs a real device.
