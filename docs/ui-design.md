# Tellyo visual refresh

## TV identity

The folded play symbol in `tellyo_mark.xml` identifies the app on the launcher
and splash screen. The full wordmark in `tellyo_logo.xml` appears in the
dashboard and player. Both use vector paths so the lettering and symbol
scale together independently of the TV's text settings.

The 16:9 launcher banner combines the wordmark with blue glass artwork.
Home uses this texture behind broadcaster logos when programme artwork
is missing. Programme photos come from the guide.

## Presentation rules (December 2026)

- Surfaces use cool near-black and charcoal. The blue play mark, progress bars
  and optional logo-derived channel colours retain Tellyo's identity.
- Most controls use a bright 3 dp outline. The menu inverts the focused
  row, and the preview highlights the play action. Reduced motion disables
  scaling and menu transitions.
- Selection: a quiet tinted fill; only the current remote target has the focus ring.
  Channel tiles use a persistent blue fill and 2 dp blue outline for the last
  browsed channel, with a 4 dp white outline and brighter fill while remotely focused.
  D-pad focus updates the browsed channel and hero preview without starting playback.
- Corners use 16 dp for channels, 14 dp for programme
  cards, 10 dp for controls and 7 dp for guide cells.
- Artwork: actual programme imagery only. A broadcaster logo provides the fallback;
  never manufacture a show image or label an unknown programme as live.
  Fit thumbnails at their original aspect ratio, aligned to the right. Do not crop
  a 16:9 thumbnail to fill the wider hero artwork area; that cuts off faces and captions.
- Typography: native sans-serif; programme title leads, channel identity follows.
- Loading/empty/error content: retain the existing data states and focus entry points.
- TV sizing: retain the existing 1672 x 941 reference-density scaling and safe edges.
- Home uses a compact rail while browsing. Moving left into the menu reveals
  its labels. Other screens keep the labels visible.
- Home shows the selected channel's upcoming schedule. When no upcoming
  programme is listed, the row also shows current programmes on other channels
  in saved order. OK takes the viewer to that programme in the full guide.
  Moving up to the channel and back down returns to the last browsed programme.
- The guide keeps its six-hour window and shifts by two hours. Short programmes
  keep their real widths and omit metadata that cannot fit. The time marker
  runs behind the cells so programme titles stay legible.
- Favourites use a filled heart for membership. Reordering starts on a key
  press in the list, so releasing Right after entering from the sidebar is safe.
- Enlarged text: the hero retains a two-line synopsis beneath the title and time.
  The extra information button is removed; the preview itself opens playback.
  Channel tiles omit their secondary time label to keep controls legible.
- Icons use Compose Material outlines with filled play and favourite symbols.
  The existing brand mark remains independent of the control icons.

## Earlier validation (October 2026)

The working-tree unit suite passed all 43 tests. Existing Home/Guide/Settings
D-pad coverage and new hero bounds checks passed all 13 tests on the API 34 TV emulator. The
new checks cover a long programme title at normal font scale and at 1.4 font scale
with reduced motion, checking that the complete player action is visible and works.

The palette's body, muted, selected metadata, button, live badge and toggle text
combinations measure at least 5.41:1 contrast. Remote focus has one bright outline;
selected programmes and channels retain quieter fills. No automatic decorative
motion, manufactured programme artwork, navigation-label changes or brand-logo
replacement was introduced.

The channel-highlight follow-up adds a stronger focused fill (secondary text
contrast 4.73:1) and a persistent selected outline (3.39:1 against its fill).
A regression checks that browsing updates the selected channel, retains the
highlight after moving focus away and does not start playback on focus alone.
All 10 Home focus and layout tests passed on the API 36 TV emulator for this
follow-up. The API 34 emulator exited during two attempts; API 36 completed using
software rendering with Vulkan disabled. Debug assembly and lint also passed.

Visual review uses actual emulator screenshots of Home, Guide, Favorites and
Settings. Screenshots are local inspection artifacts in `artifacts/ui-redesign/`.
The emulator's native 1920 x 1080 window is the verified visual target. The attempted
1280 x 720 check could not be completed: emulator 37.1.11 exited both during a live
resolution change and after launching the app from a cold 720p boot. Only the TV
launcher could be captured at 720p, so there is no verified 720p app screenshot.
The 1080p app screenshots and all instrumentation tests completed before that
emulator failure. This pass does not claim physical-TV playback or performance
certification.

Debug assembly and lint passed (0 errors, 37 warnings). The full Material icon
dependency adds roughly 10 MB to the unshrunk debug APK; release shrinking was
not changed in this visual pass.

Build and verification commands:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest '-Pandroid.testInstrumentationRunnerArguments.class=com.tellyo.app.feature.home.HomeScreenFocusTest,com.tellyo.app.feature.guide.GuideScreenFocusTest,com.tellyo.app.feature.guide.GuideScreenPerformanceTest,com.tellyo.app.feature.settings.SettingsScreenFocusTest'
```

The local Java selector workaround is documented in `docs/ui-performance.md`.
Use short ASCII SDK/AVD paths if the emulator stalls while starting from an accented
Windows profile path. These are session-only environment adjustments.
