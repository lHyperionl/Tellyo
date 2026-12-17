# Quick channel switching

## Measuring channel scrolling

Run the optional local benchmark from the repository root with JDK 17 or newer.

```powershell
.\gradlew.bat -I scripts/channel-scroll.gradle :app:testDebugUnitTest --tests "*ChannelScrollBenchmark" --rerun
```

The API 34 Robolectric fixture uses 100 channels, 4,800 programmes and a
1280 × 720 display. Each pass moves forward 24 channels and back 24, checking
the selection at both ends. The dashboard receives complete presses 130 ms
apart. The player list receives key-down events 80 ms apart. Both use a
controlled clock. The printed times measure host work including test
synchronization. They cannot establish dropped frames or TV input latency.

In the December 2026 comparison, total host time in milliseconds was as follows.

| Screen | First pass before → after | Three subsequent passes combined before → after | Repeat run after changes, first / subsequent |
| --- | ---: | ---: | ---: |
| Home | 2,109 → 1,254 | 2,601 → 1,834 | 1,475 / 1,960 |
| Player channel list | 323 → 329 | 604 → 677 | 365 / 716 |

Home updates focus, selection and playback actions immediately. A 160 ms pause
in browsing allows the programme strip and preview to update. Up and Down
apply the current channel immediately. The player list showed mixed results.
Its last pass improved from 203 to 182 ms, but its slowest keypresses varied
and the three subsequent passes took longer in aggregate. Check on a TV
with active playback before drawing conclusions about the remaining stalls.

## Controls

The fullscreen player has a full-height right-hand channel rail, flush with the
top, right and bottom screen edges. Its left edge fades from transparent into
navy over the playing stream. The channel content retains safe inset spacing
and the outer panel has square corners. It preserves the
existing navy surfaces, blue accent, broadcaster logos and native Compose
typography. Only the selected row receives the bright outline. The stream stays
full size and keeps playing behind the rail.

- During native playback, Up/Down opens the rail at the previous/next enabled
  channel. Channel+/− opens it during both native and embedded playback. Within
  the rail, Up/Down and Channel+/− move through the catalogue, wrapping at the
  ends. Held arrows repeat naturally.
- Broadcaster pages retain Up/Down while the rail is closed, so consent, login
  and player menus remain navigable. Remotes without Channel+/− can select
  another embedded channel from the dashboard after pressing Back.
- Rows show the channel number, logo, current programme and broadcast times.
  Missing guide metadata has an explicit fallback. The playing channel has a
  separate “Práve sledujete” label.
- OK commits the highlighted channel through the existing PlayChannel action.
  Confirming the already playing channel closes the rail without reloading it.
- Back closes the rail first. A subsequent Back exits playback as before.
- The rail dismisses after 10 seconds without input. Remote presses (including
  repeats and keys that leave the selection unchanged) and pointer interaction
  reset the timer. Timeout leaves the playing channel and player focus intact.
- Left/Right stays within the rail; volume and other system keys retain their
  existing handling. Closing the rail preserves player focus.

Browsing uses local state and does not resolve streams, change the selected
channel, reload broadcaster pages or recreate the media view. The Activity key
boundary covers both native PlayerView and official WebView playback. Compose
also supports key interception when the component is hosted independently.
The rail uses immediate selection and scrolling, including reduced motion.
The viewport stays still when the next selection is already fully visible;
at an edge it scrolls only enough to reveal the row. Large jumps and wrapping
position the target with one preceding row. Opening the rail starts at the
target instead of composing the start of the catalogue first.

Remote dispatch reads the latest browsing state directly and uses a cached
channel index, so multiple repeats and an immediate OK between render frames
are preserved. Programme lookup and time formatting are cached per visible
row, and static row content can skip recomposition when only selection changes.
Channel logos use ordinary asynchronous image composition with branded
loading/error fallbacks. The dashboard also caches programme preparation across
focus changes rather than repeatedly sorting each visible channel's schedule.

Design variance 5, motion intensity 3, visual density 5. The supplied frontend
skill is applied to hierarchy and brand preservation; web marketing layout,
dual-theme and image-generation requirements do not apply to this native TV UI.

Instrumentation coverage includes browse versus commit, enabled-channel wrapping,
same-channel confirmation, empty/removing channel lists, retained player focus
and composition, and real Activity Back handling for native and web routes.

## Verification

The scrolling performance follow-up builds both debug APKs and passes all 135
JVM unit tests. Lint reports 0 errors and 38 warnings. Two new instrumentation
regressions cover a 500-channel burst with reversal, wrapping and immediate OK,
and a stationary viewport when moving between visible rows. They compile, but
could not be executed in this session: the API 34 and API 36 emulators remained
offline during startup. Frame-time improvements on TV hardware have not been
measured.

For the initial implementation, debug app and instrumentation APK assembly passed. All 130 JVM unit tests and
9 targeted TV instrumentation tests passed on the API 36 emulator. Lint passed
with 0 errors and 38 warnings. The rail's layout was reviewed from the captured
fixture screenshot at `artifacts/quick-channel-switching/rail.png`.

Another active Gradle run locked the normal output directory, so verification
used an isolated build under `.gradle/quick-channel-build/`. The instrumentation
APKs were installed from that directory and the three player test classes were
run through `adb shell am instrument`. The complete device test output is saved
at `artifacts/quick-channel-switching/instrumentation.txt`.

The emulator reported no internet connection during verification. Stream
continuity is covered by retained composition/focus and the official WebView
fixture; actual live broadcaster playback was not verified in this run.

The full-height gradient follow-up passed debug app and instrumentation APK
assembly and all 6 QuickChannelSwitcher instrumentation tests. The refreshed
fixture screenshot confirms the panel touches the top, right and bottom edges
and fades into the stream on the left. Device output is saved at
`artifacts/quick-channel-switching/edge-to-edge-instrumentation.txt`.

The heading/subtitle removal and idle-dismiss follow-up passed debug assembly,
lint (0 errors, 38 warnings) and all 10 player instrumentation tests. A controlled
Compose clock regression verifies that input without a selection change resets
the 10-second deadline, expiry preserves playback/focus, and arrows reopen the
rail. The fixture screenshot was refreshed; device output is saved at
`artifacts/quick-channel-switching/idle-timeout-instrumentation.txt`.
