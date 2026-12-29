# ADR 0012: Video details panel

- Status: accepted
- Date: 2026-12-15

## Context

Phase 8 completes the player screen. Until now it showed the video, its title and the
queue. Users expect what YouTube shows under a video: description, view and like counts,
uploader, related videos and comments. Two constraints frame the design:

- `StreamInfo` extraction costs several requests, and the playback service already runs
  it for the same video when playback starts (ADR 0009).
- Comments cost extra requests that most views never need, and YouTube paginates them
  and their replies.

## Decision

- **`YouTubeRepository.comments(videoUrl)`** returns the comment count, whether comments
  are turned off, and the first page of top-level comments. Each `Comment` carries a
  `PageCursor` to its first page of replies: NewPipe Extractor serves replies from the
  same endpoint as comment pages, so `nextPage` loads both. Tested on NewPipe Extractor's
  recorded `youtubecommentsextractor/replies` responses.
- **`CachingYouTubeRepository`** wraps the real repository and shares `video(url)`
  results: concurrent callers share one extraction, and the result stays for five minutes
  in an eight-entry LRU. Failures are not kept. Extraction runs in a scope of its own, so a
  caller that is cancelled does not cancel it for the other one. Stream URLs stay valid for
  hours, far beyond five minutes. Channels and playlists are cached the same way since
  ADR 0018.
- **`VideoDetailsViewModel`** (`feature:player`) follows the playing video. It loads the
  details at once, and the comments only when the user opens the Comments tab. Replies are
  loaded per comment when shown. All work of the previous video is cancelled when the
  video changes.
- **Panel layout**: a header (title, counts, likes, uploader, expandable description), then
  tabs for the queue (when it has more than one video), related videos and comments.
  Descriptions and comments are YouTube HTML, turned into an `AnnotatedString` with
  `AnnotatedString.fromHtml`. A link to the same video with a `t` parameter (YouTube's
  timestamps, such as "2:03") seeks the player; other YouTube links open in SimplePipe and
  the rest in the browser (ADR 0016).

## Consequences

- Opening a video costs one `StreamInfo` extraction, not two. Comments cost requests only
  when read.
- Comments of live streams are a live chat, which SimplePipe does not show: the tab says
  comments are unavailable.
- Tapping a related video replaces the queue with it, like tapping a video in a list.
