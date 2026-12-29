# Website

https://hdg-agent.github.io/SimplePipe/ is the content of `site/`, published by the **Website**
workflow at each change on `main`. There is no build: what is in the folder is what is served
([ADR 0020](adr/0020-website.md)).

| File | Content |
| --- | --- |
| `index.html`, `fr/index.html` | The page, in English and in French |
| `404.html` | Page not found; its paths are absolute (`/SimplePipe/…`) |
| `assets/style.css` | Styles; the colors are the app's roles (`Color.kt`) |
| `assets/icon.svg` | Copy of `docs/brand/simplepipe-icon.svg` |
| `assets/icon-180.png`, `assets/social.jpg` | Home screen icon and link preview, rendered from the icon |
| `assets/archivo.woff2` | Heading font, OFL license in `archivo-OFL.txt` |

## Changing the page

- Change both languages together: same sections, same order.
- Only describe what the latest release does, not what is waiting on `main`.
- Do not write a version number: the download links lead to `releases/latest`.
- Keep the page free of scripts, inline styles and third-party requests. The Content Security
  Policy in each page blocks them.

To see it locally: `python -m http.server --directory site`, then http://localhost:8000/.

## Font

The font is the Archivo variable font (`@fontsource-variable/archivo`), cut down to the width,
weights and characters the page uses:

```sh
pip install fonttools brotli
fonttools varLib.instancer archivo-latin-standard-normal.woff2 wdth=118 wght=500:800 -o archivo.ttf
pyftsubset archivo.ttf --flavor=woff2 --layout-features=kern,liga,mark,mkmk \
  --unicodes=U+0020-007E,U+00A0-00FF,U+0152,U+0153,U+2013,U+2014,U+2018,U+2019,U+201C,U+201D,U+2026,U+202F \
  --output-file=site/assets/archivo.woff2
```

## GitHub setting

*Settings > Pages > Build and deployment > Source* must be **GitHub Actions**.
