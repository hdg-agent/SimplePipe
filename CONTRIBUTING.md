# Contributing to SimplePipe

## Workflow

1. Branch from `main`; one topic per branch.
2. Keep commits atomic and buildable. Use [Conventional Commits](https://www.conventionalcommits.org/):
   `feat:`, `fix:`, `refactor:`, `perf:`, `test:`, `docs:`, `build:`, `ci:`, `chore:`,
   with an optional scope (`feat(feed): …`).
3. Open a pull request against `main`. CI must pass: formatting, unit tests, lint, debug and
   release builds.
4. Update `CHANGELOG.md` under `Unreleased` for any user-visible change.
5. Releases follow [docs/RELEASING.md](docs/RELEASING.md).
6. Record any structural decision as an ADR in `docs/adr/` (copy the format of an existing one).

## Code style

- Kotlin only. Formatting is enforced by ktlint (`ktlint_official` style) with the
  Compose rules, through Spotless: run `./gradlew spotlessApply` before committing.
- UI in Jetpack Compose and Material 3. No new XML layouts.
- Coroutines and Flow for asynchronous work; dispatchers are injected (`AppDispatchers`).
- Dependencies are declared only in `gradle/libs.versions.toml`.
- Shared build configuration lives in `build-logic` convention plugins, not copied between
  modules.

## Tests

- Pure logic gets JVM unit tests (`src/test`).
- Compose UI tests run on Robolectric in the same source set: no emulator is needed.
- Anything touching NewPipe backup compatibility must be covered by tests in `core:backup`, on
  databases built from NewPipe's exported Room schemas (ADR 0003).
- A change to the Room schema increments the database version, with a migration, and commits
  the exported schema (`core/database/schemas/`): CI fails if it is missing and prints it.
