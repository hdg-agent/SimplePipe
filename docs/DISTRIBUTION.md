# Distribution

SimplePipe is published on GitHub Releases (signed APK, see RELEASING.md) and is meant for
F-Droid-compatible stores. It is not published on Google Play (decision D8).

## Store metadata

`fastlane/metadata/android/<locale>/` follows the layout that F-Droid, IzzyOnDroid and
Obtainium read:

| File | Content |
| --- | --- |
| `title.txt` | App name |
| `short_description.txt` | At most 80 characters |
| `full_description.txt` | HTML subset accepted by F-Droid |
| `changelogs/<versionCode>.txt` | What changed in that version, at most 500 characters |
| `images/icon.png` | 512 × 512 icon, rendered from `docs/brand/simplepipe-icon.svg` |
| `images/phoneScreenshots/` | To add: screenshots from a device |

Each release adds `changelogs/<versionCode>.txt` in English and French. The version code
comes from `simplepipe.versionName` (`AppVersion` in `build-logic`). For example,
`0.1.0-alpha.1` gives `100001` and `0.1.7` gives `100799`.

## IzzyOnDroid (first)

IzzyOnDroid publishes the APK attached to each GitHub release. It does not rebuild the app,
and it reads the metadata above from the repository.

1. Publish a release (RELEASING.md).
2. Open a request at https://gitlab.com/IzzyOnDroid/repo/-/issues with the repository URL.
   Mention that the APK is signed and that the release workflow builds it from the tag.

## F-Droid (later)

F-Droid builds the app from source. The build already meets its requirements:

- no proprietary dependency (NewPipe Extractor, AndroidX and OkHttp are free software);
- no dependency metadata block in the APK (`dependenciesInfo` is off);
- reproducible builds, checked by the **Reproducibility** workflow.

Because the build is reproducible, F-Droid can ship the APK signed with our key rather
than its own. Users can then switch between GitHub, IzzyOnDroid and F-Droid without
reinstalling.

The submission is a merge request to https://gitlab.com/fdroid/fdroiddata that adds
`metadata/com.hdg.simplepipe.yml`. That file lists the build recipe, the version tags, and
`AllowedAPKSigningKeys`, which is the SHA-256 of our signing certificate:
`4552e815f8bf60b0b4132c036156e0819e2206fef08b6c90497c27d1d9308834`.
