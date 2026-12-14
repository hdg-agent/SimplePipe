# ADR 0004: CI cost policy

- Status: accepted
- Date: 2026-12-14
- Requested by: Jean (free GitHub account)

## Context

The repository is public: on GitHub-hosted standard runners, Actions minutes are free for
public repositories and do not consume the account's included usage. Artifact storage
(500 MB on the Free plan) and cache storage (10 GB per repository) are still limited, and
the policy must stay sound if the repository ever becomes private (about 2,000 Linux
minutes a month on the Free plan).

## Decision

- CI runs on pull requests to `main` only, not again on the merge to `main`.
- Draft pull requests and changes limited to Markdown, `docs/` or `LICENSE` do not run CI.
- A new push cancels the run in progress for the same pull request.
- One job, one Gradle invocation with `--continue`: a single runner start, a single
  configuration phase, every failure reported at once. 30-minute timeout.
- Gradle caching through `gradle/actions/setup-gradle`, writable from pull requests since
  they are the only trigger, with cache cleanup.
- Artifacts: the debug APK on success and the reports on failure only, kept 3 days.
- Dependabot: monthly, one grouped pull request per ecosystem.
- No emulator tests in CI until they are needed; they will then run on demand
  (`workflow_dispatch` or a label), not on every push.

## Consequences

- Each pull request costs one run per push, about the time of a cached Gradle build.
- `main` is only as good as the pull requests merged into it: merge only on green CI, and
  enable branch protection with the `Format, test, lint, assemble` check when convenient.
