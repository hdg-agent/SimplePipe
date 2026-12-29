# Releasing

Releases are published on GitHub by `.github/workflows/release.yml` when a version tag is
pushed, or when the workflow is started by hand on `main`. Each release carries
one signed production APK, `SimplePipe-vX.Y.Z.apk`, and a `SHA256SUMS.txt` file. Tags with a
suffix (`v0.2.0-beta.1`) are published as pre-releases.

## Versioning

- The version lives in one place: `simplepipe.versionName` in `gradle.properties`.
- Format: `MAJOR.MINOR.PATCH` or `MAJOR.MINOR.PATCH-(alpha|beta|rc).N` (Semantic Versioning).
- The version code is derived from it (`AppVersion` in `build-logic`), so it always increases
  with the version and a pre-release always sorts before its final release.

## One-time setup: signing key

The signing key identifies the app forever: Android refuses an update signed with another
key. Keep the keystore and its passwords in a password manager and an offline backup.

1. Create the keystore on your own machine (never in CI):

   ```sh
   keytool -genkeypair -v -keystore simplepipe-release.jks -alias simplepipe \
     -keyalg RSA -keysize 4096 -validity 10000
   ```

   On Windows, `keytool` ships with Android Studio
   (`"C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe"`) and with any JDK.
   Android Studio can also create it: *Build > Generate Signed App Bundle or APK > Create new*.
   The keystore is PKCS12, so the key password is the keystore password.

2. Encode it:
   - Linux: `base64 -w0 simplepipe-release.jks > keystore.b64`
   - macOS: `base64 -i simplepipe-release.jks -o keystore.b64`
   - Windows (PowerShell):
     `[Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\simplepipe-release.jks")) | Set-Content -NoNewline keystore.b64`
3. In the repository, Settings > Secrets and variables > Actions, add:

   | Secret | Value |
   | --- | --- |
   | `SIGNING_KEYSTORE_BASE64` | content of `keystore.b64` |
   | `SIGNING_KEYSTORE_PASSWORD` | keystore password |
   | `SIGNING_KEY_ALIAS` | `simplepipe` |
   | `SIGNING_KEY_PASSWORD` | key password |

4. Delete `keystore.b64`.

## Publishing a release

1. In a pull request:
   - set `simplepipe.versionName`;
   - rename the `Unreleased` section of `CHANGELOG.md` to `## [X.Y.Z] - YYYY-MM-DD` and add
     a new empty `Unreleased` section;
   - add `fastlane/metadata/android/{en-US,fr-FR}/changelogs/<versionCode>.txt`
     (DISTRIBUTION.md);
   - run the **Performance** workflow on the branch and commit the Baseline Profile it
     produces (PERFORMANCE.md), then run **Reproducibility**, which must pass.
2. Merge it once CI is green.
3. Tag the merge commit on `main` and push the tag:

   ```sh
   git switch main && git pull
   git tag -s vX.Y.Z -m "SimplePipe vX.Y.Z"   # -a instead of -s without a GPG key
   git push origin vX.Y.Z
   ```

Without git at hand, step 3 can be done from GitHub instead: *Actions > Release > Run
workflow* on `main`. The run tags `main` with `v` + `simplepipe.versionName` itself (as
`github-actions[bot]`, annotated, unsigned), after the APK is built and verified. It stops if
that tag already exists: merge the version bump of step 1 first.

The workflow checks that the tag matches `simplepipe.versionName` and that the changelog has
a matching section, builds and signs the APK, verifies the signature, then publishes the
release with the changelog section and the signing certificate fingerprint as notes.

## Installing with Obtainium

In [Obtainium](https://github.com/ImranR98/Obtainium), add the app with:

- Source URL: `https://github.com/hdg-agent/SimplePipe`
- Include prereleases: on to follow alpha and beta versions, off for stable versions only.
- APK filter (optional): `SimplePipe-v.*\.apk`

Users can compare the certificate fingerprint published in the release notes with the one
Obtainium or `apksigner verify --print-certs` reports.
