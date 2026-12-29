# Performance

## Baseline Profile

A Baseline Profile lists the classes and methods used at startup and on the common screens.
Android compiles them ahead of time when the app is installed, instead of interpreting them
on first use, so startup and the first scrolls are faster.

- `:baselineprofile` holds the generator (`BaselineProfileGenerator`) and the benchmarks
  (`StartupBenchmark`). They follow the same journey: start, the three tabs, settings.
- The profile is committed under `app/src/release/generated/baselineProfiles/` and packaged
  with every release build. `profileinstaller` applies it on devices whose store does not.
- The committed profile dates from 2026-12-15, before `0.1.0`: it does not cover the screens
  added since.
- It is never generated during a normal build (`automaticGenerationDuringBuild = false`).

### Updating it

Before a release, or after a change to startup or the main screens:

1. Run the **Performance** workflow (Actions > Performance > Run workflow) on the branch.
2. Download its artifact and copy `baselineProfiles/*.txt` over
   `app/src/release/generated/baselineProfiles/`.
3. Commit the change in a pull request.

Locally, with an Android SDK, the same is `./gradlew :app:generateBaselineProfile`. Gradle
downloads and runs the emulator itself (managed device `pixel6Api34`).

Known limitation: the journey finds the tabs by their visible label, which the icon-only bottom
bar (ADR 0013) no longer shows, and skips a tab it does not find. Until `Journeys.kt` looks for
content descriptions instead, a new profile would not cover the Subscriptions and Library tabs.

## Benchmarks

`StartupBenchmark` measures cold startup without compilation and with the profile, and frame
timings while browsing. On the CI emulator, only the comparison between the two runs is
meaningful; absolute numbers need a physical device:

```sh
./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.enabledRules=Macrobenchmark
```

Results are written as JSON in
`baselineprofile/build/outputs/connected_android_test_additional_output/`.

### Latest results

Performance run 49517903369 (2026-12-15, `main` at 7b2f503, emulator `pixel6Api34`). Medians
over 10 iterations:

| Benchmark | Result |
| --- | --- |
| Cold startup, no compilation | 842 ms to initial display |
| Cold startup, Baseline Profile mode | 864 ms to initial display |
| Browsing the tabs | 132 frames, CPU time per frame P50 83.6 ms, P90 107.1 ms |

On this emulator the two startup modes are within noise. The profile's gain has to be
measured on a physical device with the command above.

## Cost

Both workflows are manual (`workflow_dispatch`): an emulator run takes about 20 minutes,
which pull requests should not pay (ADR 0004).
