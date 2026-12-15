# ADR 0011: Release engineering

- Status: accepted
- Date: 2026-12-15

## Context

Phase 7 prepares the first public release. The plan (decision D8) is signed GitHub
releases, IzzyOnDroid first, then F-Droid, and no Google Play. The app must start fast on
low-end devices, and the CI budget is that of a free GitHub account (ADR 0004).

## Decision

- **Baseline Profiles** with the `androidx.baselineprofile` plugin and a `:baselineprofile`
  test module. The generated profile is committed and shipped with release builds;
  `profileinstaller` applies it where the store does not. It is regenerated on demand, not
  on every build.
- **Macrobenchmark** startup and frame benchmarks live in the same module. They run in the
  manual **Performance** workflow on a Gradle managed emulator (AOSP image, API 34). Emulator
  timings are only used to compare runs; absolute numbers come from a physical device.
- **Reproducible builds** are verified by the manual **Reproducibility** workflow. It builds
  the unsigned release twice, from two directories without any cache, and compares the
  bytes. The APK carries no dependency metadata block. Its VCS info depends only on the
  commit.
- **Store metadata** lives in `fastlane/metadata/android` (en-US, fr-FR), the format F-Droid,
  IzzyOnDroid and Obtainium read.
- Benchmark build types are signed with the debug key when no release key is configured,
  so that they install in CI. Release signing is unchanged (RELEASING.md).

## Consequences

- Pull request CI keeps its cost: the new workflows only run when started by hand.
- A release checklist step is to run Performance (commit the new profile) and
  Reproducibility (must pass) before tagging.
- Store submissions are made by the maintainer (DISTRIBUTION.md); they speak for the
  project and cannot be automated from CI.
