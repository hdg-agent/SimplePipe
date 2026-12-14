# ADR 0001: Full rewrite instead of an incremental fork

- Status: accepted
- Date: 2026-12-14
- Decided by: Jean

## Context

SimplePipe starts as a fork of NewPipe 0.29.3 (commit `710fd8d`). That code base mixes
293 Java and 181 Kotlin files, Fragments with XML layouts and RxJava, a Kotlin Multiplatform
module, and support for five streaming services. SimplePipe keeps only YouTube and wants a
modern Compose interface.

Two strategies were considered: an incremental hard fork (remove, rename, then migrate
screen by screen) or a full rewrite.

## Decision

SimplePipe is a full rewrite on a new code base:

- History starts on the orphan branch `main`. The original NewPipe code stays, unmodified,
  on `dev` as a reference.
- NewPipe Extractor is reused as a library for YouTube access.
- NewPipe backup formats are treated as an external contract (see ADR 0003).

## Consequences

- Clean architecture and stack from the first commit, without legacy constraints.
- Feature parity with NewPipe on YouTube takes longer; NewPipe remains usable alongside
  until the player is delivered.
- Logic copied or adapted from NewPipe keeps its GPL-3.0 license and attribution.
