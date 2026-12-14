# ADR 0003: NewPipe backup compatibility as an external contract

- Status: accepted
- Date: 2026-12-14

## Decision

NewPipe formats are handled in a dedicated module (`core:backup`, phase 1), isolated from
the SimplePipe data model:

| NewPipe format | Import | Export |
| --- | --- | --- |
| Subscriptions JSON | YouTube entries kept, others reported | Same format |
| YouTube Takeout | Supported through NewPipe Extractor | Not applicable |
| Backup zip, `newpipe.db` (schema v1 to v9) | Read-only raw SQLite, mapped to the SimplePipe schema in one transaction | Optional "NewPipe format" export producing a v9 database |
| Backup zip, `preferences.json` | Explicit key mapping, unknown keys ignored | Minimal set |
| Backup zip, `newpipe.settings` (Java serialization) | Never read | Never written |

Watched state is explicit in SimplePipe. On import, a video is watched if NewPipe
considered it watched; on NewPipe export, watched is written as full playback progress.

## Consequences

- The SimplePipe schema can evolve freely; only the mapping code depends on NewPipe.
- Real NewPipe backups (v0.21 to v0.29) are kept as test fixtures and checked in CI,
  including a NewPipe to SimplePipe to NewPipe round trip.
