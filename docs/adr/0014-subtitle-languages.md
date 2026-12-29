# ADR 0014: Subtitle languages

- Status: accepted
- Date: 2026-12-15

## Context

Until 0.1.0, the player offered the subtitle tracks YouTube lists for a video (written
subtitles, then automatic captions) and kept the chosen language for the next videos of the
session (ADR 0009). Two needs were left out:

- Choosing a language once, for every video, instead of in each session.
- Reading a video that has no subtitles in that language. Most videos only have automatic
  captions in their spoken language, but YouTube translates any caption track on request:
  its caption URL takes a `tlang` parameter.

## Decision

- **Setting**: `Settings.subtitleLanguage`, an IETF BCP 47 tag or null for none (the default,
  so nothing changes for users who do not set it). It is chosen in *Settings > Player*, or in
  the player's settings sheet, among the device's language and about twenty common YouTube
  languages (`Settings.SUBTITLE_LANGUAGE_CHOICES`).
- **Selection**: the playback service applies it as Media3's preferred text language, with
  text tracks enabled, through `SubtitleLanguagePreference`. A track in that language, or in a
  regional variant of it (`en` matches `en-GB`), is shown automatically. Choices made in the
  player's sheet still apply to the session only.
- **Translation**: when a video has no track in that language, `SubtitleSources` adds one more
  side-loaded track: YouTube's translation (`tlang`) of the automatic captions, or of the first
  written track when there are none. Its format id marks it as translated, and the sheet labels
  it "(auto-translated)". Only the chosen language is translated: each side-loaded track is a
  download when the video is prepared, so offering every language as a track would cost one
  request per language for every video. Since ADR 0018, a track is
  only downloaded once shown.
- **Change while playing**: when the setting changes and the playing video has no track in the
  new language, the service replaces the current queue entry with itself at the same position.
  The deferred source cannot update an entry in place, so the entry is resolved again (from the
  five-minute extraction cache, ADR 0012) and gets the translated track.

## Consequences

- A user who sets French reads French subtitles on every video that has captions at all.
- Translations are machine translations of often machine-made captions: their quality is
  YouTube's.
- Changing the language while a video plays costs a short rebuffer.
- A video without any caption track gets no subtitles, whatever the setting.
