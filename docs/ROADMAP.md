# Roadmap

| Phase | Scope | Exit criterion |
| --- | --- | --- |
| 0. Foundation | Gradle, modules, Compose shell, theme, Koin, Navigation 3, CI, docs | Empty app starts; baseline startup time and APK size recorded |
| 1. Data and compatibility | Room schema, `core:backup`, NewPipe import and export | A real NewPipe backup imports without loss on YouTube data |
| 2. YouTube access | `core:extractor` over NewPipe Extractor, channel, search, video details | Repositories tested on recorded responses |
| 3. Subscriptions and feed | Subscriptions, deep feed (RSS + paginated Videos tab), watched filters, groups, background refresh | Daily use of the feed possible |
| 4. Library | Local and remote playlists, history, search and channel screens | |
| 5. Player | Media3, background playback, picture-in-picture, queue | Parity with NewPipe on YouTube |
| 6. Settings and polish | Settings, subtitles, accessibility, final logo. No downloads (decision D7, reversed in phase 14) | |
| 7. Release | Signing, reproducible builds, Baseline Profiles, Macrobenchmark, F-Droid | First public release |
| 8. Completion | Video details panel (description, related videos, comments), theme in the logo's red, media disk cache, NewPipe preferences import, Compose UI tests | |
| 9. 0.1.0 and after | Fullscreen button, watched filter in the top bar, Shorts setting, compact bottom bar, per-screen ViewModels (ADR 0013); default subtitle language with YouTube translation (ADR 0014) | 0.1.0 published 2026-12-15 |
| 10. Player comfort | Comment sort, watched videos on channels, double-tap seek, remembered speed and quality, fill the screen, ambient mode, hold for 2× (ADR 0015) | |
| 11. Links and robustness | Share and open in the browser, YouTube links opened in SimplePipe (share, links, search, descriptions), extractor failures never crash, local crash report (ADR 0016) | |
| 12. YouTube rate limits | Reused visitor identities, paced and capped feed refresh, stop and back off after a 429, YouTube check in a web view (ADR 0017) | Fewer 429 reports on device |
| 13. Recovery and caching | Subtitles loaded on demand, playback that resumes after refused URLs or a lost connection, retried requests, offline-aware feed refresh, indexed feed (ADR 0018) | |
| 14. Downloads | Videos saved for offline playback, a downloads screen with the space used, a maximum quality, a swipe in the feed to download (ADR 0019) | A downloaded video plays in airplane mode |

Next candidates, not scheduled: IzzyOnDroid then F-Droid listing (store screenshots needed),
real NewPipe backups as test fixtures, an updated Baseline Profile and Macrobenchmark results
on a physical device (PERFORMANCE.md).
