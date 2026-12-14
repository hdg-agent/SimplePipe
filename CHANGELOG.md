# Changelog

All notable changes to this project are documented in this file.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project
uses [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Added

- YouTube access (`core:extractor`, NewPipe Extractor v0.27.1): search with filters and
  suggestions, channel header and Videos tab, channel RSS feed, video details, pagination,
  and errors with an explainable reason (ADR 0005).
- NewPipe import and export (`core:backup`): backup zip from any NewPipe database schema
  (1 to 9) and subscriptions JSON, merged idempotently, YouTube items only; export to both
  formats, restorable in NewPipe (ADR 0003).
- Local database (`core:database`, Room, schema 1): subscriptions and groups, videos,
  explicit watched state and resume position, watch history, local and bookmarked playlists,
  search history.
- Project foundation: Gradle version catalog and convention plugins, `app` and
  `core:designsystem` modules.
- Application shell in Jetpack Compose: Material 3 theme with dynamic color, navigation bar
  (Feed, Subscriptions, Library) and Settings, built on Navigation 3.
- Dependency injection with Koin.
- Placeholder adaptive launcher icon with monochrome layer.
- English and French strings.
- CI on GitHub Actions, pull requests only (formatting, unit tests, lint, debug and release
  builds, APK size), tuned for cost (ADR 0004),
  and monthly grouped Dependabot updates.
- Release workflow: pushing a `vX.Y.Z` tag publishes a GitHub release with a signed APK,
  ready for Obtainium. Version code derived from a single `simplepipe.versionName`.
