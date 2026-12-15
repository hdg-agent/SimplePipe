# Performance

## Baseline Profile

A Baseline Profile lists the classes and methods used at startup and on the common screens.
Android compiles them ahead of time when the app is installed, instead of interpreting them
on first use, so startup and the first scrolls are faster.

- `:baselineprofile` holds the generator (`BaselineProfileGenerator`) and the benchmarks
  (`StartupBenchmark`). They follow the same journey: start, the three tabs, settings.
- The profile is committed under `app/src/release/generated/baselineProfiles/` and packaged
  with every release build. `profileinstaller` applies it on devices whose store does not.
- It is never generated during a normal build (`automaticGenerationDuringBuild = false`).

### Updating it

Before a release, or after a change to startup or the main screens:

1. Run the **Performance** workflow (Actions > Performance > Run workflow) on the branch.
2. Download its artifact and copy `baselineProfiles/*.txt` over
   `app/src/release/generated/baselineProfiles/`.
3. Commit the change in a pull request.

Locally, with an Android SDK, the same is `./gradlew :app:generateBaselineProfile`. Gradle
downloads and runs the emulator itself (managed device `pixel6Api34`).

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

## Cost

Both workflows are manual (`workflow_dispatch`): an emulator run takes about 20 minutes,
which pull requests should not pay (ADR 0004).
