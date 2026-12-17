# Development

## Requirements

- JDK 17 or newer.
- Android SDK 35.
- An Android TV device or emulator running Android 6.0 or newer.

Set `JAVA_HOME` and `ANDROID_HOME` to your local installations and add Android SDK platform-tools to `PATH`.

## Build, test and run

On Windows:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.tellyo.app/.MainActivity
```

On Linux/macOS, use `bash ./gradlew` for Gradle commands.

TV instrumentation tests use `:app:connectedDebugAndroidTest` and require a running emulator or device. Live-provider tests are opt-in.

The Windows TV emulator launcher is `scripts/start-tv-emulator.ps1`; keep its terminal open. See the [emulator setup notes](emulator-startup-validation.md) for previous startup investigations.

## Playback and configuration

Tellyo uses native Media3 playback for STVR, Slovak and selected Czech IPTV feeds, and configured authorized HLS/DASH streams. Markíza, JOJ and TA3 use official web players. Embedded players have an optional built-in ad-host filter, enabled by default; it does not remove ads inside a broadcast. See [embedded ad filtering](embedded-ad-filtering.md).

The bundled channel catalogue and cached programme data provide local fallbacks. An authorized HTTPS metadata endpoint can supply channels, provider routes and XMLTV. See the [configuration contract](authorized-metadata.md).

The **Signed Android release** workflow publishes signed public updates on default-branch pushes. See [update setup and signing](app-updates.md).

## Further documentation

- [UI design](ui-design.md) and [TV navigation fixes](tv-ux-fixes-2026-10-04.md).
- [Channel switching and scrolling](quick-channel-switching.md).
- [IPTV validation](iptv-validation.md) and [programme guide coverage](programme-guide-validation-2026-10-06.md).
- [Czech IPTV selection and validation](czech-iptv-validation.md).
- [Code review, fixes and test results from 6 October 2026](app-code-review-fixes-2026-10-06.md).
