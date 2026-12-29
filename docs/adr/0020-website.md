# ADR 0020: Website

- Status: accepted
- Date: 2026-12-29
- Requested by: Jean

## Context

The project was only presented by its README, in English, on a page meant for developers. Users
need a page that says what the app does and how to install it, in the app's two languages.
It must cost almost no CI time (ADR 0004) and keep the app's promises: light, no tracking.

## Decision

- **GitHub Pages**, deployed by a workflow (`pages.yml`) from `site/` on `main`. No `gh-pages`
  branch: the site is reviewed and versioned with the code.
- **Plain HTML and CSS**, no generator, no JavaScript. One page in two languages does not justify
  a toolchain to keep up to date. Reconsider beyond a few pages.
- **English at the root, French in `/fr/`**, linked with `hreflang`. No automatic redirect: the
  visitor chooses.
- **No third-party request**: the font is served by the site, and a Content Security Policy
  allows nothing but the site's own images, styles and font.
- **No version number** on the page: the links lead to the latest release, so publishing a
  release needs no change to the site.
- **A drawing of the app** made in HTML with its real colors and icons, captioned as a drawing,
  until there are screenshots from a device (also missing for the stores, DISTRIBUTION.md).

## Consequences

- The two language files are changed by hand, together.
- Changes limited to `site/` do not run the Android CI.
- The page repeats some of the README: a feature added or removed must be updated in both.
