# SimplePipe

A lightweight, privacy-friendly YouTube client for Android, focused on local
subscriptions, a rich subscription feed and watched/unwatched tracking.

> Status: early development (phase 0, foundation). Not usable yet.

## Goals

- YouTube only, no account: subscriptions, playlists and history stay on the device.
- A subscription feed that goes further back than the 15 latest videos per channel.
- Explicit watched / unwatched state, with filters and bulk actions.
- Import and export compatible with [NewPipe](https://github.com/TeamNewPipe/NewPipe) backups.
- A modern Material 3 interface, built with Jetpack Compose.

The full plan is in [docs/ROADMAP.md](docs/ROADMAP.md) and the main decisions in
[docs/adr](docs/adr).

## Installation

Signed APKs are attached to each [GitHub release](https://github.com/hdg-agent/SimplePipe/releases).
To get updates automatically, add this repository to [Obtainium](https://github.com/ImranR98/Obtainium)
(details in [docs/RELEASING.md](docs/RELEASING.md#installing-with-obtainium)).

## Building

Requirements: JDK 21 and the Android SDK (compile SDK 37.1).

```sh
./gradlew assembleDebug          # debug APK, application id com.hdg.simplepipe.debug
./gradlew testDebugUnitTest      # unit tests
./gradlew spotlessApply          # format Kotlin, Gradle and XML files
./gradlew lintDebug              # Android lint
```

## Project layout

| Module | Role |
| --- | --- |
| `app` | Application shell: activity, navigation, dependency injection |
| `core:backup` | NewPipe backup and subscriptions import and export |
| `core:data` | Repositories: subscriptions and feed refresh |
| `core:database` | Room database: subscriptions, videos, watched state, history, playlists |
| `core:designsystem` | Material 3 theme and shared UI components |
| `core:extractor` | YouTube access through NewPipe Extractor (pure Kotlin/JVM) |
| `core:player` | Media3 playback service: queue, background playback, notification, resume positions |
| `core:ui` | UI shared by features: video, channel and playlist rows, paging, errors, "Add to playlist" |
| `baselineprofile` | Baseline Profile generator and startup benchmarks (manual workflow) |
| `feature:channel` | Channel screen: header, subscribe, videos |
| `feature:feed` | Feed screen: watched filter, groups, Shorts, pull to refresh |
| `feature:library` | Library tab: local playlists, saved playlists, history |
| `feature:player` | Player screen, mini player, picture-in-picture, quality, audio language and speed |
| `feature:playlist` | YouTube playlist screen, with saving to the library |
| `feature:search` | Search screen: suggestions, history, filters, results |
| `feature:settings` | Settings screen: theme, feed, player, privacy, about |
| `feature:subscriptions` | Subscriptions screen: list, unsubscribe, NewPipe import and export |
| `build-logic` | Gradle convention plugins shared by all modules |

## Relationship with NewPipe

SimplePipe is a ground-up rewrite inspired by NewPipe. It relies on
[NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor) and reads and writes
NewPipe backup formats. The NewPipe code base this project was forked from remains
available, unmodified, on the `dev` branch for reference.

SimplePipe is not affiliated with or endorsed by NewPipe e.V. "NewPipe" is a registered
word mark of NewPipe e.V.

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md).

## License

[GPL-3.0-or-later](LICENSE).
