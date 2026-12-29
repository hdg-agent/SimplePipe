# ADR 0006: Subscription feed storage and refresh

- Status: accepted
- Date: 2026-12-14

## Context

NewPipe's feed reads each channel's RSS feed, which lists only its 15 latest uploads: a busy
channel pushes older videos out before they are seen. SimplePipe's feed should go further
back without hammering YouTube on every refresh.

## Decision

- **Storage** (database schema 2, automatic migration from 1): `feed_items` links a video to
  the subscription it was fetched for; `subscription_refresh` records the last quick and full
  refreshes and the last error of each subscription. Videos gain `is_short` and
  `availability`.
- **Two kinds of refresh**, chosen per subscription by `FeedRefreshPolicy`:
  - *full*: the channel's Videos tab, page by page, back to the horizon (180 days by default,
    at most 10 pages). It runs when a subscription never had one, or every 7 days. It also
    updates the channel's name, avatar and subscriber count.
  - *quick*: the RSS feed, one light request. It is the only source of Shorts, which the
    Videos tab does not list.
- **Merging**: a video is stored once, by canonical URL. A refresh never loses what another
  source knew better: RSS has no duration, and the Videos tab only gives approximate dates
  ("3 weeks ago") that RSS dates replace.
- **Failures are per subscription**: one failing channel is recorded with its reason and
  does not stop the others. A refresh already running is waited for, not duplicated.
  Four subscriptions are fetched in parallel (three since ADR 0017).
- **Retention**: after each refresh, feed videos older than the horizon are deleted unless
  the user has a watched state, a history entry, a playlist entry or a download (ADR 0019) for
  them.
- **Background refresh**: WorkManager runs the refresh every 6 hours while a network is
  available and the battery is not low. Workers get their dependencies from Koin's worker
  factory. Subscriptions are refreshed least recently refreshed first, and each one is saved
  when it ends, so a run that WorkManager stops (after about ten minutes) is continued by the
  next one.
- **Reading**: the feed is a Room `Flow`, filtered by group, watched state and Shorts, with
  a limit that the UI raises while scrolling.

## Consequences

- The first refresh after an import costs one request per subscription and page; later
  ones mostly one RSS request per subscription.
- `core:data` holds this logic, between the database and `core:extractor`, and is tested with
  an in-memory database and a fake `YouTubeRepository`.

## Revisions

- 2026-12-15: the horizon, the background interval and Wi-Fi only became settings (ADR 0010);
  the values above are the defaults.
- 2026-12-19: refreshes are spaced, full ones are capped per run and spread over time, and a
  429 stops the run (ADR 0017).
- 2026-12-23: a refresh stops when the device is offline, and the feed query uses an index on
  the upload date (ADR 0018).
