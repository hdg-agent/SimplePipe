# ADR 0017: YouTube rate limits (HTTP 429)

- Status: accepted
- Date: 2026-12-19

## Context

Users get many HTTP 429 (*Too Many Requests*) answers from YouTube, even after changing VPN
server, while a browser on the same IP reads YouTube without trouble. The IP alone does not
explain it: what differs is how SimplePipe's requests look and how many it sends.

- **Visitor identities.** Before each player request, NewPipe Extractor (v0.27.1,
  `YoutubeStreamHelper`) asks YouTube for a new `visitorData` (`youtubei/v1/visitor_id`), once for
  the WEB client and once for the visionOS client. Every opened video thus shows YouTube two new
  visitors from the same IP, a pattern no browser has: a browser keeps one identity for months.
- **Bursts.** A feed refresh fetched four subscriptions at a time with no pause; a full
  refresh (channel page, Videos tab, up to ten pages) came back for every subscription seven
  days after the previous one, so subscriptions imported together all came due the same day.
  A pull-to-refresh refetched everything, even seconds after the previous one.
- **No back-off.** After a 429, the refresh went on with the other subscriptions, and the
  periodic worker reported a success. More requests during a block only make it last.
- **No captcha.** YouTube's 429 points to a captcha (`google.com/sorry`). NewPipe lets the user
  solve it in a web view and sends the resulting `GOOGLE_ABUSE_EXEMPTION` cookie with its
  requests (`ReCaptchaActivity`); SimplePipe only told the user to retry later.

NewPipe itself throttles its feed (3 subscriptions in parallel, a 6–12 s pause every 50 YouTube
channels, a configurable "outdated" threshold) and shuffles its order.

## Decision

- **`YouTubeSession`** (`core:extractor`, one instance provided by `core:data`): records each 429
  from a YouTube or Google host with the page that shows the captcha, and starts a pause that
  doubles on each 429 in a row (2 min, 4, 8… up to 60 min, or YouTube's `Retry-After` if
  longer). The first successful YouTube request ends it. It also holds the cookies of a solved
  check, saved in private `SharedPreferences` (`youtube_session`) so that they survive restarts.
- **`OkHttpDownloader`** reports 429s and successes to the session and adds the saved cookies to
  every request to `youtube.com`, `google.com` and `googleapis.com`, after the extractor's own
  consent cookie.
- **`VisitorDataCache`**: `visitor_id` answers are reused for 6 hours, per URL, body (client,
  version, language, country; no video id) and user agent. They are forgotten after a 429.
- **YouTube check** (`app`, `YouTubeVerificationScreen`): a web view with SimplePipe's user agent
  (Google ties the exemption to it) opens the blocked page, or YouTube's home for API calls a
  browser cannot replay. Cookies are gathered on every page, from `CookieManager` and from the
  `google_abuse` URL parameter (`VerificationCookies`), and saved when the screen is left (*Done*
  or back). They are merged into the saved ones, and the block ends so that the user can retry.
  The screen opens from a snackbar shown once per block on any screen (`RateLimitPrompt`), and
  from *Settings > Privacy > YouTube check*.
- **Feed refresh pace** (`FeedRefreshPolicy`, `FeedRepository`):
  - subscriptions refreshed, or tried, less than 15 minutes ago are skipped;
  - 3 subscriptions in parallel instead of 4, starts spaced by 150–450 ms, and a 6–12 s pause
    every 50 subscriptions;
  - at most 20 full refreshes per run; the other subscriptions due for one get the RSS refresh
    and wait for a later run;
  - each subscription's full refresh interval gets a fixed extra delay of 0 to 3 days, derived
    from its id, so that imported subscriptions spread over time;
  - the first 429 (`BlockedByYouTube`) stops the run: subscriptions not started are left for
    later (`RefreshReport.skipped`) and the report says `rateLimited`. No refresh starts during
    the session's pause;
  - the background worker answers `Result.retry()` when rate limited, with an exponential
    backoff from 30 minutes, instead of waiting for its next period.
- The feed's snackbar says when YouTube stopped a refresh; the error message of a blocked screen
  points to the YouTube check.

## Consequences

- Opening videos makes two fewer requests each (visitor identities) after the first one, and
  the identity stays stable like a browser's.
- A large feed refreshes more slowly: about 3 subscriptions per second at most, plus the batch
  pauses (200 subscriptions take a little over a minute instead of a few seconds). A new import
  gets its full history over several runs; RSS shows the 15 latest videos of every channel at
  once.
- The verification cookies are tied to the IP that earned them; after a VPN change they may no
  longer help and a new check may be needed. They are kept in the app's private storage only.
- When YouTube blocks without showing a captcha, the web view gathers YouTube's ordinary
  cookies (visitor identity), which SimplePipe then sends like a browser would. Whether that
  alone avoids the block cannot be verified from CI; field reports will tell.
- The media requests to `googlevideo.com` (playback) are not covered: they do not answer 429
  in the reports so far and keep their own client (ADR 0009).
