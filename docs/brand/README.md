# SimplePipe brand

![Logo at several sizes and launcher masks](preview.png)

The logo is a play sign drawn as a pipe that is open at its tip, with a drop flowing out.
It stands for videos streamed simply, from YouTube to the viewer.

| File | Use |
|---|---|
| `simplepipe-icon.svg` | Full-color icon: red `#FF0033` background (recognisable as a YouTube client), white pipe and drop |
| `simplepipe-icon-monochrome.svg` | One-color variant (themed icons, store listings on light backgrounds) |

The app's adaptive icon (`app/src/main/res/drawable/ic_launcher_*.xml`) uses the same
paths. The canvas is 108 × 108 and the content stays inside the 66 dp safe circle, so
every launcher mask (circle, squircle, rounded square) keeps it whole. The red tells at a
glance that the app plays YouTube; the shape stays SimplePipe's own (no YouTube logo).
