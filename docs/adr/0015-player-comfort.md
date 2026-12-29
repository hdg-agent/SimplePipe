# ADR 0015: Comment order, ambient mode and remembered playback choices

- Status: accepted
- Date: 2026-12-16

## Context

Requests after 0.1.1: sort comments by newest or most liked, remember the speed and quality,
fill the screen with the video, and a glow in the video's colors around it (ambient mode), which
can be turned off.

## Decision

- **Comment order**: YouTube offers two orders, "Top comments" (relevance, mostly likes and
  replies) and "Newest first"; there is no strict "most liked" order to ask for. NewPipe Extractor
  v0.27.1 only reads the default one. The `next` response it reads first for a video also holds
  the comments panel's sort menu, whose entries are continuation tokens. `CommentSortMenu.kt`
  makes that request with the extractor's own public helpers, takes the second entry ("Newest",
  told apart by position since titles are localized) and reads it as an ordinary comments page.
  This needs NewPipe's `nanojson` at compile time, pinned to the commit the extractor uses. The
  newest order does not repeat the comment count; the view model keeps the one it knows.
  Sorting loaded comments on the device was rejected: with 20 comments a page, it would only
  reorder what happens to be loaded.
- **Remembered choices**: `Settings.playbackSpeed` and `Settings.videoHeight` (a fixed quality,
  null for automatic). `PlaybackDefaults`, in the playback service, applies them when the service
  starts and saves any later change made on the player, whatever controller made it. They can also
  be set in *Settings > Player*. A fixed quality applies on any network; the per-network limits
  (ADR 0010) bound the automatic quality only.
- **Fill the screen**: a control switches the video between fitting its area and filling it
  (cropped, `ContentScale.Crop`), for the session. Cropping was preferred to distorting the image.
- **Ambient mode** (`Settings.ambientMode`, on by default): with it, the video renders to a
  `TextureView`, whose frames can be read back; a 16 × 9 pixel copy of the frame is taken about
  once a second while playing, scaled up with bilinear filtering and blurred, and drawn behind
  the video (in the bars left when the video does not fill its area) and as a halo under the
  video in portrait. Without it, and in picture-in-picture, the video keeps the cheaper
  `SurfaceView`. The glow is hidden while the video fills the screen.
- **Double tap**: on the right half of the video it seeks forward, on the left half back, by the
  player's increments (10 s); repeated double taps add up in the indicator. Single taps now wait
  for the double-tap timeout before showing or hiding the controls. Live streams do not seek.
- **Hold for 2×** (added 2026-12-29): holding the right half of the video plays at 2× until the
  finger lifts or the gesture is interrupted. Nothing happens when paused, on live streams or at
  2× already. `SpeedBoost`, shared by the player screen and the playback service (same process),
  tells `PlaybackDefaults` not to save that speed. A custom session command was rejected: more
  code for a state that never leaves the process. TalkBack users have the speed setting instead.
- **Pause without controls** (added 2026-12-29): pausing hides the controls at once and a tap
  shows them again; they then hide after 3 s, as during playback. They stay while the video
  loads, once it has ended and while the seek bar is dragged (`ControlsVisibility`).
- **Autoplay** (added 2026-12-29, `Settings.autoplayNext`, on by default): off, the playback
  service sets ExoPlayer's `pauseAtEndOfMediaItems`, so the player stops at the end of each
  video and play goes on to the next one. The queue is kept, and the choice also holds in the
  background. The controls show at that point, as at the end of the queue.
- **Camera cutout** (added 2026-12-29): the full-screen player gets no window insets from the app
  shell, whose defaults (`ScaffoldDefaults.contentWindowInsets`) include the cutout and left a bar
  beside the video. The top and bottom controls and the error message pad themselves by the
  cutout; the video, the glow and the centered controls use the whole screen. A 16:9 video on a
  wider screen still leaves room on both sides unless *Fill the screen* is on.
- **Screen on** (added 2026-12-28): the video surface carries Compose's `keepScreenOn` modifier
  while the player plays or loads, in the player and in picture-in-picture. It follows the
  play / pause button's state, so a paused, ended, failed or suppressed (phone call) playback
  lets the screen turn off after the device's delay. The mini player and background playback,
  which show no video, never hold the screen. There is no setting: this is what users expect of
  a video player. The service's wake lock only keeps the CPU and network awake.
- **Channel videos** show the user's watched state and resume position, read from the database
  by URL (`VideoStateDao.observeByUrls`, in chunks of 500 to stay under SQLite's parameter limit).

## Consequences

- One more request per sort change; the newest order costs the same two requests as the top one.
- If YouTube moves the sort menu, the newest order falls back to the top order (no token found)
  rather than failing.
- Ambient mode costs a `TextureView` (slightly more GPU work than a `SurfaceView`) and a tiny
  read-back each second; turning it off restores the previous rendering exactly.
