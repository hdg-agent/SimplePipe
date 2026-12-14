# ADR 0003: NewPipe backup compatibility as an external contract

- Status: accepted
- Date: 2026-12-14

## Decision

NewPipe formats are handled in a dedicated module (`core:backup`, phase 1), isolated from
the SimplePipe data model:

| NewPipe format | Import | Export |
| --- | --- | --- |
| Subscriptions JSON | YouTube entries kept, others reported | Same format |
| YouTube Takeout | Supported through NewPipe Extractor (phase 2) | Not applicable |
| Backup zip, `newpipe.db` (schema v1 to v9) | Raw SQLite on a temporary copy, upgraded with NewPipe's own migrations, then merged into the SimplePipe schema in one transaction | "NewPipe format" export producing a v9 database |
| Backup zip, `preferences.json` | Ignored until SimplePipe has settings to map; then explicit key mapping, unknown keys ignored | Not written, so that NewPipe keeps its own settings on restore |
| Backup zip, `newpipe.settings` (Java serialization) | Never read | Never written |

Watched state is explicit in SimplePipe. On import, a video is watched if NewPipe
considered it finished (less than 60 s left and at least 3/4 played), with no resume
position; on NewPipe export, watched is written as full playback progress.

Imports merge and are idempotent: existing items are matched by URL (or query, or playlist
name and content) and kept, a watched flag is never cleared, and non-YouTube items are
counted and skipped.

## Consequences

- The SimplePipe schema can evolve freely; only the mapping code depends on NewPipe.
- Tests build NewPipe databases from NewPipe's exported Room schemas (oldest published, 2,
  and latest, 9) and check a SimplePipe to NewPipe to SimplePipe round trip. Real NewPipe
  backups (v0.21 to v0.29) will be added as fixtures when available.

## Revisions

- 2026-12-14: implementation details (temporary copy and migrations, `preferences.json`
  deferred, merge rules) recorded with the first version of `core:backup`.
