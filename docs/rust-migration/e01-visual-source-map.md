# E01 source map — Yumior visual evidence

Scope: this maps the manual capture requests in
`TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md` to source coverage and records
what is missing for image-based comparison. It is not a test receipt.

## Available source evidence

- The dedicated test runner and checker are
  `Tools/android-smoke/run_picker_app_tests.sh --yumior` and
  `Tools/android-smoke/check_yumior_device_suite.py`. The acceptance file
  defines 18 methods in 14 classes, but these source files do not prove a run.
- Component assertions live under
  `TMessagesProj_AppTests/src/androidTest/java/org/telegram/ui/`:
  `YumiorNativeControlsTest`, `YumiorNativeFormsTest`,
  `YumiorNativeGroupedRowsTest`, `YumiorHeaderRenderingTest`,
  `YumiorStatusRenderingTest`, `YumiorAppearanceContrastTest`,
  `YumiorDisabledRowsTest`, `YumiorFormActionStatesTest`,
  `YumiorNativeWheelControlsTest`, `YumiorPreviewDirectionTest`,
  `YumiorProgressRasterTest`, `YumiorNativeSwitchLifecycleTest`,
  `YumiorDashboardRtlRowsTest`, and `YumiorNativeGraySectionTest`.
- `YumiStylePickerRenderingTest` exercises production carousel construction
  on software Canvas and can optionally export eight private diagnostic PNGs.
  It does not compare them to reviewed images. `YumiStyleStudioLayoutTest`
  covers layout structure only.
- `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md` specifies whole-screen captures
  A–H; `YUMIOR_DESIGN.md` and `design-lab/` are specifications/concepts, not
  running-app screenshots.

## Acceptance rows versus evidence

| Acceptance | Source coverage found | Golden/capture gap | Status |
|---|---|---|---|
| A–B hub and scrolling | `YumiorDashboardRtlRowsTest`, `YumiorHeaderRenderingTest` check component geometry/RTL and selected pixels. | No top/scrolled full hub screenshots, update-state comparison, or exact APK/device receipt. | Source only; NOT RUN |
| C appearance/style | `YumiorAppearanceContrastTest`; `YumiStylePickerRenderingTest` checks carousel and sampled Canvas pixels. | No applied/canceled running-screen captures for light/dark/custom accent; diagnostic PNG export is not a golden. | Source only; NOT RUN |
| D narrow/large text/translations | Controls, forms, wheel and grouped-row tests exercise selected width/font/RTL cases. | No full-screen Ukrainian/English/Russian/German captures or longest-label comparison. | Source only; NOT RUN |
| E themes/custom accent | Contrast and sampled view pixels are covered by component tests. | No whole-screen theme set bound to one test APK/device/configuration. | Source only; NOT RUN |
| F search/rebuild | Existing native suite has no explicit full search open/result/back/rebuild route capture in its named class map. | No running search screenshots, live-row highlight or rebuilt-filter receipt. | NOT RUN |
| G form/keyboard | `YumiorNativeFormsTest` and `YumiorFormActionStatesTest` cover synthetic controls/modal/action state. | No keyboard-visible phone capture, cancel/reopen flow, or real route receipt. | Source only; NOT RUN |
| H lyrics/player | No Yumior suite class exercises the lyrics player or line-change animation. | No player/lyrics capture or reduced-motion receipt. | NOT RUN |
| Six detail pages, TalkBack, landscape/tablet | Component classes cover selected controls, roles, labels and layouts. | No route-wide TalkBack utterance, device form-factor, orientation, screenshot or recording evidence. | NOT RUN |

## Golden image inventory

Checked-in files under `TMessagesProj_AppTests/` include no `.png`, `.jpg`,
`.webp`, `.golden`, or `.snap` visual reference. The optional style-picker
export writes generated diagnostics into private app storage and does not
perform baseline comparison. Any future capture must bind build/APK identity,
device and Android version, density/viewport, font scale, locale, orientation,
theme/accent and interaction state; reviewed normalized goldens and explicit
mask/tolerance policy are still absent.

**E01 disposition:** visual baseline inventory is source-complete for the
named component suite, but whole-screen goldens and device receipts are absent.
Screen-level parity remains **NOT VERIFIED**.
