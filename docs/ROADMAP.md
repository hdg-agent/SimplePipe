# Roadmap

| Phase | Scope | Exit criterion |
| --- | --- | --- |
| 0. Foundation | Gradle, modules, Compose shell, theme, Koin, Navigation 3, CI, docs | Empty app starts; baseline startup time and APK size recorded |
| 1. Data and compatibility | Room schema, `core:backup`, NewPipe import and export | A real NewPipe backup imports without loss on YouTube data |
| 2. YouTube access | `core:extractor` over NewPipe Extractor, channel, search, video details | Repositories tested on recorded responses |
| 3. Subscriptions and feed | Subscriptions, deep feed (RSS + paginated Videos tab), watched filters, groups, background refresh | Daily use of the feed possible |
| 4. Library | Local and remote playlists, history, search and channel screens | |
| 5. Player | Media3, background playback, picture-in-picture, queue | Parity with NewPipe on YouTube |
| 6. Settings and polish | Settings, subtitles, accessibility, final logo. No downloads (decision D7) | |
| 7. Release | Signing, reproducible builds, Baseline Profiles, Macrobenchmark, F-Droid | First public release |
| 8. Completion | Video details panel (description, related videos, comments), theme in the logo's red, media disk cache, NewPipe preferences import, Compose UI tests | |
