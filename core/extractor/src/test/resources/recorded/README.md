# Recorded YouTube responses

Each folder holds request and response pairs recorded by NewPipe Extractor's test suite,
copied from tag `v0.27.1` of <https://github.com/TeamNewPipe/NewPipeExtractor>
(`extractor/src/test/resources/mocks/v1/org/schabi/newpipe/extractor/services/youtube/`),
copyright NewPipe contributors, licensed under GPL-3.0-or-later. Only the JSON formatting was
changed (minified).

| Folder | Source |
| --- | --- |
| `channel-kurzgesagt` | `youtubechannelextractor/kurzgesagt` |
| `comments-replies` | `youtubecommentsextractor/replies` |
| `feed-kurzgesagt` | `youtubefeedextractor/kurzgesagt` |
| `feed-terminated` | `youtubefeedextractor/notavailable` |
| `playlist-short` | `youtubeplaylistextractor/continuationss` (mocks 0, 4 and 5: playlist without continuation) |
| `playlist-unavailable` | `youtubeplaylistextractor/notavailable` |
| `search-channels` | `search/youtubesearchextractor/channel` |
| `search-videos` | `search/youtubesearchextractor/videos` |
| `suggestions-hello` | `youtubesuggestionextractor` |
| `video-audio-tracks` | `stream/youtubestreamextractordefault/audiotracklanguage` |
| `video-live` | `stream/youtubestreamextractorlivestream` |
| `video-unlisted` | `stream/youtubestreamextractorunlisted` |

When the extractor is upgraded, copy the same folders from the new tag.
