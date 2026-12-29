<p align="center">
  <img src="docs/brand/simplepipe-icon.svg" width="112" alt="SimplePipe logo">
</p>

<h1 align="center">SimplePipe</h1>

<p align="center">
  A lightweight, private YouTube client for Android.<br>
  No Google account, no ads, no tracking: your subscriptions and history stay on your device.
</p>

<p align="center">
  <a href="https://hdg-agent.github.io/SimplePipe/">Website</a> ·
  <a href="https://hdg-agent.github.io/SimplePipe/fr/">Site en français</a>
</p>

<p align="center">
  <a href="https://github.com/hdg-agent/SimplePipe/releases"><img alt="Latest release" src="https://img.shields.io/github/v/release/hdg-agent/SimplePipe?include_prereleases&sort=semver"></a>
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-3DDC84">
  <a href="LICENSE"><img alt="License: GPL-3.0-or-later" src="https://img.shields.io/badge/license-GPL--3.0--or--later-blue"></a>
</p>

## Features

**Subscriptions and feed**
- Local subscriptions, organised in groups, refreshed in the background (interval and Wi-Fi
  only are configurable).
- A deep feed: months of videos per channel, not only the 15 latest of the RSS feed.
- Watched and unwatched state on every video, with resume positions. The eye in the top bar
  switches between unwatched, all and watched videos; Shorts can be hidden in the settings.

**Library and search**
- Downloads, to watch videos in the app without a connection, from a video's menu or by swiping
  it in the feed: a list with the space each one uses, where they can be deleted, and a
  maximum quality in the settings.
- Local playlists, playlists saved from YouTube, and a watch history you can pause or clear.
- Search with suggestions, filters (videos, channels, playlists) and a local query history.
- Channel and playlist screens; channel videos show what you watched.

**Player**
- Background playback with system media controls, picture-in-picture, a queue, "Play next".
- Fullscreen (under the camera cutout too), fill-the-screen, double-tap seeking, 2× while
  holding the right side of the video, every quality and audio language,
  playback speed; the speed and a chosen quality are remembered; a quality limit on mobile data.
- Ambient mode: a glow in the video's colors around it (can be turned off).
- Subtitles and automatic captions, with a default language for every video. A video without
  subtitles in that language gets YouTube's automatic translation.
- A details panel: description with working timestamps, related videos and comments with
  their replies, sorted by top or newest.
- A 512 MB media cache, so seeking back and replaying do not download the same bytes again.
- Playback resumes by itself, at the same position, when the network changes or comes back
  within ten minutes.

**Links and sharing**
- Share any video, channel or playlist, or open it in the browser, from its menu, the player
  or the channel and playlist screens.
- Opens YouTube links: share one to SimplePipe from any app, paste it in the search field, or
  tap it in a description or a comment. Videos start at the link's time.
- To open YouTube links from other apps directly in SimplePipe (Android 12+): *App info >
  Open by default > Add links*.

**NewPipe compatibility**
- Imports NewPipe backups (`.zip`, database versions 1 to 9) and subscription exports
  (`.json`), and can apply the NewPipe settings SimplePipe shares.
- Exports in NewPipe's formats, so moving back to NewPipe stays possible.

**Interface**
- Material 3 and Jetpack Compose, in the logo's red, light and dark, with optional dynamic
  colors. One compact top bar and an icon-only bottom bar.
- English and French. TalkBack support across lists, player and settings.
- When YouTube rate limits the app, a check in a web view (*Settings > Privacy > YouTube
  check*) proves that you are not a robot, as in a browser.
- After a crash, the next start offers to share its report; nothing is sent automatically.

What SimplePipe deliberately leaves out: other services than YouTube, trending and
category pages, live and donation menus.

## Install

Signed APKs are attached to each [GitHub release](https://github.com/hdg-agent/SimplePipe/releases).
For automatic updates, add `https://github.com/hdg-agent/SimplePipe` to
[Obtainium](https://github.com/ImranR98/Obtainium)
([details](docs/RELEASING.md#installing-with-obtainium)). IzzyOnDroid and F-Droid are planned
([docs/DISTRIBUTION.md](docs/DISTRIBUTION.md)); SimplePipe will not be on Google Play.

Coming from NewPipe: in NewPipe, *Settings > Backup and restore > Export database*, then in
SimplePipe, *Subscriptions > Import* and pick the `.zip`. Both apps can be installed side by side.

## Build

Requirements: JDK 21 and the Android SDK (compile SDK 37.1). Gradle and every other tool
are fetched by the wrapper.

```sh
./gradlew assembleDebug          # debug APK, application id com.hdg.simplepipe.debug
./gradlew testDebugUnitTest      # unit and Robolectric Compose UI tests
./gradlew lintDebug              # Android lint
./gradlew spotlessApply          # format Kotlin, Gradle and XML files
```

Release builds are reproducible: building the same commit twice gives the same bytes
(checked by the Reproducibility workflow).

## Architecture

Kotlin only, Jetpack Compose and Material 3, Koin, Navigation 3, Room, DataStore, Media3,
WorkManager, Coil and OkHttp. YouTube is reached through
[NewPipe Extractor](https://github.com/TeamNewPipe/NewPipeExtractor), behind the
`core:extractor` module. Each structural decision has an ADR in [docs/adr](docs/adr).

| Module | Role |
| --- | --- |
| `app` | Application shell: activity, navigation, dependency injection, incoming links, YouTube check, crash report, Baseline Profile |
| `core:backup` | NewPipe backup and subscriptions import and export, NewPipe settings |
| `core:data` | Repositories: subscriptions, feed refresh, library, history, downloads, search, settings |
| `core:database` | Room database: subscriptions, videos, watched state, history, playlists, downloads |
| `core:designsystem` | Material 3 theme and colors |
| `core:extractor` | YouTube access through NewPipe Extractor (pure Kotlin/JVM): playback sources, comments, links, rate limits |
| `core:player` | Media3 playback service: queue, background playback, notification, media cache, resume, recovery after errors, subtitle language and translation; download worker |
| `core:ui` | UI shared by features: video, channel and playlist rows, video menu, swipe to download, sharing, paging, errors, "Add to playlist", drop-down settings, top-bar actions |
| `feature:channel` | Channel screen: header, subscribe, videos |
| `feature:feed` | Feed screen: watched filter (top-bar eye), groups, pull to refresh, swipe to download |
| `feature:library` | Library tab: local playlists, saved playlists, history, downloads |
| `feature:player` | Player screen, mini player, fullscreen, picture-in-picture, details panel, quality, audio, subtitles, speed |
| `feature:playlist` | YouTube playlist screen, with saving to the library |
| `feature:search` | Search screen: suggestions, history, filters, results |
| `feature:settings` | Settings screen: appearance, feed, player, privacy, about |
| `feature:subscriptions` | Subscriptions screen: list, unsubscribe, NewPipe import and export |
| `baselineprofile` | Baseline Profile generator and startup benchmarks (manual workflow) |
| `build-logic` | Gradle convention plugins shared by all modules |

## Documentation

| Document | Content |
| --- | --- |
| [ROADMAP.md](docs/ROADMAP.md) | Phases and their scope |
| [docs/adr](docs/adr) | Architecture decision records |
| [CHANGELOG.md](CHANGELOG.md) | User-visible changes |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Workflow, commit and code style, tests |
| [RELEASING.md](docs/RELEASING.md) | Signing key, versioning, publishing a release, Obtainium |
| [DISTRIBUTION.md](docs/DISTRIBUTION.md) | Store metadata, IzzyOnDroid and F-Droid |
| [PERFORMANCE.md](docs/PERFORMANCE.md) | Baseline Profile and benchmarks |
| [WEBSITE.md](docs/WEBSITE.md) | Website: content rules, font, publication |
| [docs/brand](docs/brand) | Logo and color sources |

## Relationship with NewPipe

SimplePipe is a ground-up rewrite inspired by NewPipe. It relies on NewPipe Extractor and
reads and writes NewPipe backup formats. The NewPipe code base this project was forked
from remains available, unmodified, on the `dev` branch for reference.

SimplePipe is not affiliated with or endorsed by NewPipe e.V. "NewPipe" is a registered
word mark of NewPipe e.V.

## License

SimplePipe is free software, released under the [GPL-3.0-or-later](LICENSE).
