# ADR 0005: YouTube access through NewPipe Extractor, in a pure JVM module

- Status: accepted
- Date: 2026-12-14

## Context

SimplePipe reads YouTube without an account or an API key, like NewPipe. Parsing YouTube is
a moving target that NewPipe Extractor maintains; reimplementing it would be a project of its
own.

## Decision

- `core:extractor` wraps NewPipe Extractor, pinned to the version NewPipe ships
  (v0.27.1). It is only published on JitPack, which Gradle uses for the
  `com.github.TeamNewPipe` group alone (exclusive content).
- The module is pure Kotlin/JVM: it needs no Android API, so its tests run on the plain JVM.
- Extractor types stay inside the module. Other modules see `YouTubeRepository` and SimplePipe's
  model (`VideoItem`, `ChannelDetails`, `SearchResults`, `VideoDetails`, ...), and errors as
  `ExtractionException` with a reason the UI can explain (network, blocked by YouTube,
  unavailable, age or country restriction, paid, parsing).
- Video URLs are canonicalized to `watch?v=` URLs: RSS feeds give `/shorts/` URLs for the same
  videos that search and channel tabs give as watch URLs, and the database identifies videos
  by URL.
- HTTP goes through OkHttp, adapted from NewPipe's downloader (desktop user agent, brotli,
  HTTP 429 reported as a captcha request).
- The app enables core library desugaring, as NewPipe does, because the extractor uses Java
  APIs newer than minSdk 26. R8 rules ship inside the module's jar.
- Pagination uses an opaque in-memory `PageCursor`: after process death, a list reloads
  from its first page.

## Tests

- Mapping and error translation: unit tests on extractor objects built in memory.
- Downloader: OkHttp MockWebServer.
- Repository: YouTube responses recorded by NewPipe Extractor's own test suite for the same
  version, replayed by a downloader that fails on any request not recorded. NewPipe
  Extractor is set up exactly as its tests do (localization, consent, seeded random numbers),
  so it sends the recorded requests. Covered: channel RSS feed, terminated channel, channel
  header and Videos tab, video and channel search with pagination, search suggestions.
- Video details have no recorded test yet: NewPipe's recordings of video pages include the
  player JavaScript and weigh several megabytes. Mapping is covered by unit tests.

## Consequences

- Upgrading the extractor means updating the version and the recordings together, from the
  same NewPipe Extractor tag.
- NewPipe's restricted-mode cookie is not used. Its captcha-solving flow came later, as the
  YouTube check (ADR 0017).
