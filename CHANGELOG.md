# Changelog

All notable changes to this project are documented in this file.
The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project
uses [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Added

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
