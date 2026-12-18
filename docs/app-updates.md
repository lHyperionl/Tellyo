# Public app updates

Tellyo checks the latest public GitHub release once after the first Activity
frame on launch. The check runs off the main thread and survives Activity
recreation. A newer compatible Android `versionCode` produces a remote-friendly
Slovak dialog with **Aktualizovať** and **Neskôr**. Choosing Later dismisses the
automatic offer until the next launch. Startup check failures are silent.

**Nastavenia → Údržba → Skontrolovať aktualizácie** runs the same check on
demand, including after **Neskôr**. The button shows progress, failure or
the absence of a compatible release. An available update opens the normal
confirmation dialog. Repeated presses share an ongoing check.

Debug builds display **vývojová verzia** in Settings and skip the public
update check. Release builds read the installed signing certificate and
only offer an APK when its manifest contains a matching `signerSha256`.
This field is the SHA-256 digest of the signing certificate's DER bytes.
Older clients ignore the added field. New clients skip releases that omit it.

The initial offer leaves playback running. Accepting the update pauses native
playback and releases the embedded web player so the TV does not have to stream
video behind the download. Dismissing the dialog restores the previous screen.
An embedded channel opens its official player again.

The download shows progress and a cancel action. The
app verifies its exact size, SHA-256, package name, version code and signing
certificate before offering **Nainštalovať**. This opens Android's system
installer using a read-only FileProvider URI. Android 8+ may first ask the user
to allow Tellyo to install apps. Declining permission or cancelling the system
installer leaves the ready update available to retry. Android 6/7 use the
device-wide unknown-sources setting. The app never installs silently.

If an older build closes while downloading, open the official
[tellyo.apk](https://github.com/lHyperionl/Tellyo/releases/latest/download/tellyo.apk)
with the TV's file manager and choose **Update**. Installing over a compatible
copy keeps favourites and settings.

Connection and integrity errors allow retry. If Android cannot read the
package or signature, or the actual signer differs, the app discards the
APK and offers **Zavrieť**. Changing installation permissions cannot fix a
certificate mismatch.

### Moving from 0.1.0

Both development and release-signed copies used this version number. Older
copies can still offer an incompatible update. Open the official
[tellyo.apk](https://github.com/lHyperionl/Tellyo/releases/latest/download/tellyo.apk)
in the TV's installer over the existing copy first. If Android confirms a
signature conflict, record your favorites and settings before removing the
old copy. Uninstalling clears local data. Then install the official APK.

## Automatic releases

The **Signed Android release** workflow runs on pushes to the default branch
(`main` or `master`), stable `vMAJOR.MINOR.PATCH` tags, and manual dispatch.
Every run tests, lints, builds and signs the APK before publishing a release
in the same repository. Pull requests use the verification workflow and
never receive signing secrets or publish an update.

- `versionCode` is `1000 + GITHUB_RUN_NUMBER` of the release workflow. Keep
  this workflow's run counter when maintaining the pipeline; if replacing
  the workflow, raise the offset above the largest published version code.
- Default-branch/manual runs use `versionName = 0.1.<versionCode>` and tag
  `build-<versionCode>`. Stable version tags use the tag's version name.
- Public assets are `tellyo.apk` and `tellyo-update.json`. Packaging runs
  the APK verifier from Android SDK Build Tools 35.0.0 and requires one
  signer. The official repository also checks that the certificate matches
  builds 1001–1003 before publishing. The manifest includes the certificate
  digest, Gradle's APK output metadata and the APK's checksum.
- Uploads finish while the release is a draft, so a TV cannot see an incomplete
  release. Reruns do not replace published assets; an older run cannot become
  latest over a newer build. Auto-generated `build-*` tags do not retrigger
  the `v*` release workflow.
- AABs remain workflow artifacts for possible store distribution. The
  GitHub APK updater is intended for direct distribution on TVs.

## Repository setup

The repository must be public for TVs to read releases without credentials.
The release job uses its built-in `GITHUB_TOKEN` with `contents: write`; no
personal access token or separate distribution repository is needed.

Commit and push the updater, workflows and MIT license to `main` to activate
the pipeline. The first successful run creates the first public release;
before that the startup check safely finds no update.

Configure these GitHub Actions repository secrets under Settings → Secrets
and variables → Actions. All releases must use the same signing key:

| Secret | Value |
| --- | --- |
| `TELLYO_KEYSTORE_BASE64` | Base64 of the release keystore bytes |
| `TELLYO_KEYSTORE_PASSWORD` | Keystore password |
| `TELLYO_KEY_ALIAS` | Release key alias |
| `TELLYO_KEY_PASSWORD` | Key password |

Initial setup configured all four secrets and saved the signing backup on
the development workstation under `%USERPROFILE%\.tellyo\signing\`.
`tellyo-release.jks` holds the release key, and
`tellyo-release.credentials.xml` holds Windows-protected credentials for
the current Windows account. Export the password privately when making a
backup for a different machine, because Windows protection is account-specific.

Back up the release keystore and its credentials privately. Do not commit
them. Changing or losing the signing key prevents installed builds from
accepting future updates. An existing debug APK uses a different certificate:
install the first official release manually (uninstall the debug build first
if Android reports a signature conflict). Builds predating this updater also
need one manual installation. Subsequent official builds offer updates at launch.

The default update repository is `lHyperionl/Tellyo`. Forks should set the
`TELLYO_UPDATE_REPOSITORY` environment variable or `-PtellyoUpdateRepository=owner/repo`
when building locally. CI automatically uses `GITHUB_REPOSITORY`.
Version overrides are `TELLYO_VERSION_CODE` / `TELLYO_VERSION_NAME` or
`-PtellyoVersionCode=...` / `-PtellyoVersionName=...`.

## Checks

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
python -m unittest discover -s scripts -p test_update_release.py
.\gradlew.bat :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.tellyo.app.feature.update.UpdatePromptFocusTest,com.tellyo.app.core.update.AndroidUpdateDownloaderTest"
```

Unit tests cover newer/equal/older versions, incompatible devices, missing
and unfinished releases, URL and manifest validation, HTTP failures, download
integrity/size limits and cleanup, consent, dismissal, retry and cancellation.
Release-script tests cover metadata generation, draft-before-upload ordering,
immutable published reruns and preventing latest-release downgrades. TV tests
exercise Update, Later, Cancel and Install using the remote.

Validation on 12 October 2026: debug and signed release builds, unit tests
and lint passed. Each variant ran 126 unit tests with zero failures and one
skipped live-provider test. All five release-script tests passed, and the
release APK verified with Android signing schemes v1, v2 and v3. Instrumentation
tests compiled, but execution was blocked by both installed TV emulators
remaining offline before app installation.

## Android 9 guide refresh crash (18 December 2026)

After each install or update, Android 9 runs the app under its JIT until the
next background compile. During that window, a runtime bug aborted Tellyo about
20 seconds after launch during the programme-guide refresh, with "GC tried to
mark invalid reference 0xebadde09" in logcat. Several updates in one day kept a
Mi Box 4 in that window. The same build ran without problems once fully
compiled ahead of time.

- `app/src/main/baseline-prof.txt` lists the guide's code path, so Android's
  background compile (`speed-profile`) covers it. On the Mi Box, 3 of 3 refreshes
  completed after that compile, compared with 3 of 3 aborts before it.
- Until that compile runs, the refresh happens in the separate `:epg` process
  (`EpgRefreshService`). An abort there stops only the refresh; the TV interface
  and playback keep running, and Room keeps the last saved guide.
  `EpgRefreshCrashGuard` then postpones the next attempt by 15 minutes, doubling
  up to 6 hours, so the refresh does not crash every few minutes.
