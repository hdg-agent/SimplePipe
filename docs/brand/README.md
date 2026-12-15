# SimplePipe brand

![Logo at several sizes and launcher masks](preview.png)

The logo is a rounded play sign cut by a diagonal slash: the familiar "play", made
SimplePipe's own by the cut, which also reads as the stripped-down, simpler take on it.

| File | Use |
|---|---|
| `simplepipe-icon.svg` | Full-color icon: diagonal red gradient `#FF2A4D` → `#D9001F` (recognisable as a YouTube client), white cut play sign |
| `simplepipe-icon-monochrome.svg` | One-color variant (themed icons, store listings on light backgrounds) |

The app's adaptive icon (`app/src/main/res/drawable/ic_launcher_*.xml`) uses the same
paths: the cut is geometry (two clipped halves), not a red stroke, so it stays exact over the
gradient and transparent in the monochrome icon. The canvas is 108 × 108 and the content stays inside the 66 dp safe circle, so
every launcher mask (circle, squircle, rounded square) keeps it whole. The red tells at a
glance that the app plays YouTube; the shape stays SimplePipe's own (no YouTube logo).

## Colors

The app's color schemes (light and dark, `core/designsystem/.../theme/Color.kt`) derive from
the logo's red `#FF0033` with Material Color Utilities; `color-scheme.mjs` prints them. The
primary roles keep the brand's red, while surfaces stay near-neutral so that thumbnails stand
out. Dynamic colors (wallpaper-based, Android 12+) stay available in the settings, off by
default.
