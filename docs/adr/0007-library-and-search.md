# ADR 0007: Library and search data

- Status: accepted
- Date: 2026-12-14

## Context

Phase 4 adds local playlists, bookmarked YouTube playlists, the watch history and search.
The tables exist since schema 1 (they carry NewPipe's data on import); this phase defines
how the app reads and changes them. No schema change is needed.

## Decision

- **Videos are stored once**, by canonical URL, whatever lists them (feed, playlist,
  history). Storing a video merges it with what is known: a known duration, exact date or
  uploader is never replaced by a source that lacks it.
- **Local playlists** keep positions `0..n-1`. A video may appear several times. Removing or
  moving an item rewrites the playlist's items in one transaction: positions are part of the
  primary key, so renumbering in place could collide, and playlists are small.
  The thumbnail is the chosen one if the user pinned it, else the first item's.
- **Bookmarked playlists** store what YouTube showed when last opened (name, thumbnail,
  uploader, count); opening one refreshes the bookmark. Their videos are read from YouTube,
  not stored.
- **History** keeps NewPipe's model: an entry per viewing session, and playing the same video
  again right after increments the latest entry's repeat count. Lists show one row per video
  with its last viewing and total count. Removing a video from the history keeps its watched
  state and position.
- **Search history** stores each query once, dated by its latest use. Suggestions while
  typing match past queries by literal prefix (`%` and `_` are escaped), then YouTube's.

## Consequences

- Playlists and history survive a feed prune, which keeps any video they reference.
- History recording is ready for the player (phase 5), which calls `HistoryRepository.record`.
