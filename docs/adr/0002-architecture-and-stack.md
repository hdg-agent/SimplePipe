# ADR 0002: Architecture and technical stack

- Status: accepted
- Date: 2026-12-14

## Decision

- Android only. Kotlin, Jetpack Compose, Material 3. Single activity.
- Layers: UI (Compose screens and ViewModels), domain (repositories exposing Flow),
  data (Room, NewPipe Extractor, Media3, WorkManager). Unidirectional data flow.
- Navigation 3, with `NavKey` routes serialized by kotlinx.serialization.
- Dependency injection with Koin.
- Gradle: version catalog, convention plugins in `build-logic`, one module per feature
  (`feature:*`) and per shared concern (`core:*`), added when first needed.
- SDK levels: minSdk 26, targetSdk 36, compileSdk 37.1. Java toolchain 21.
- Quality gates in CI: Spotless with ktlint and Compose rules, Android lint, unit tests,
  debug and release builds with R8.
- Dependency updates through Dependabot. CI cost policy in ADR 0004.

## Consequences

- minSdk 26 drops Android 7 devices in exchange for current AndroidX libraries.
- detekt is not enabled yet: its Kotlin 2.5 compatible release is still alpha. To revisit
  when it is stable.
