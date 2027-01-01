# E01 — Yumior visual baseline inventory

## Scope and evidence

This is a source and fixture inventory for the Android Yumior UI. It does not
claim that a device suite was run, that any screenshot was captured, or that
the current rendering is visually approved. The repository has **zero
committed Yumior screenshot/golden image fixtures** under
`TMessagesProj_AppTests/`. There are no checked-in `.png`, `.jpg`, `.webp`,
`.golden`, or `.snap` files in that module.

`design-lab/concepts/01.html` through `20.html` are browser concept pages,
not captures of the Android application and not raster regression oracles.
The index and concept SVGs likewise describe proposed visual directions; they
must not be treated as production-screen goldens.

## Existing rendering and layout coverage

The native Yumior suite is explicitly wired by
`Tools/android-smoke/run_picker_app_tests.sh`; its source inventory is checked
by `Tools/android-smoke/check_yumior_device_suite.py`. The documented suite is
14 instrumented classes / 18 test methods, all checking the isolated
`me.yumigram.app.web.pickerqa` target. The static wiring checker states that
it does not run Android. The relevant per-class coverage is:

| Instrumentation class | Methods | Existing visual/layout evidence |
| --- | ---: | --- |
| `YumiorNativeControlsTest` | 1 | Actual choice, radio and switch components across width, font scale, direction and theme; measured bounds, full labels and accessibility nodes. |
| `YumiorNativeFormsTest` | 1 | Synthetic form and native modal at short viewport, large text and RTL; view drawing and action reachability. |
| `YumiorNativeGroupedRowsTest` | 5 | Row measure/draw/rebind, grouped surface edge pixels, layout and label geometry; full-row touch, accessibility, delayed touch and keyboard activation. |
| `YumiorHeaderRenderingTest` | 1 | Opaque header and native list viewport geometry/alignment, including rendered header pixel checks and RTL scrollbar edge. |
| `YumiorStatusRenderingTest` | 1 | Update status/card and progress-band rendering at phone widths; in-memory Canvas sample assertions. |
| `YumiorAppearanceContrastTest` | 1 | Contrast and preview overlay transparency checks on actual view rendering. |
| `YumiorDisabledRowsTest` | 1 | Disabled row ink/role, theme and flat-rebind behavior; in-memory pixel checks. |
| `YumiorFormActionStatesTest` | 1 | Native action roles, enabled states and absence of tinted backing, with bitmap sample checks. |
| `YumiorNativeWheelControlsTest` | 1 | Native wheel controls in RTL and large text; inactive apply state and rendered control pixels. |
| `YumiorPreviewDirectionTest` | 1 | Preview strip logical ordering and offset in RTL. |
| `YumiorProgressRasterTest` | 1 | Progress track raster at zero, known and unknown values with RTL mirroring. |
| `YumiorNativeSwitchLifecycleTest` | 1 | Detached switch settles checked state and retires only plain motion. |
| `YumiorDashboardRtlRowsTest` | 1 | Dashboard metadata and pinned row physical/locale ordering. |
| `YumiorNativeGraySectionTest` | 1 | Title-only section at large text and RTL; reset feedback and backing pixels. |

These tests provide component-level geometry, semantic and selected pixel
assertions. They do not store whole-screen reference images. In particular,
the documented acceptance matrix asks for actual hub, settings, appearance,
search, form and player captures across themes/locales, but that matrix is a
procedure rather than a capture receipt.

### Style picker instrumentation

`TMessagesProj_AppTests/src/androidTest/java/org/telegram/ui/YumiStylePickerRenderingTest.java`
tests the production carousel factory with synthetic localized preview data.
It lays out 320 dp at 200% font and 412 dp at 100%, checks card/navigation
structure and selection semantics, then draws cards to Android software
Canvas and checks sampled pixels. By default it writes no image. Its optional
PNG export writes eight offscreen renders for four cards at both viewport
configurations to the isolated app's private `files/picker-renders/` directory,
with names by width and style key. Those generated files are diagnostic
captures, not checked-in golden fixtures and the test does not compare them to
a baseline. `YumiStyleStudioLayoutTest` covers Studio layout; it is also not a
golden screenshot test.

The runner's `--yumior` path explicitly refuses the legacy picker render
export. This restriction does not create visual evidence or imply that a
normal picker run occurred.

## Missing visual fixtures for a migration oracle

No stable whole-screen capture set is currently checked in for before/after
comparison. The following fixture groups are missing if E01 is to support
screen-level visual parity claims:

1. Yumior hub at top and scrolled system rows, including pinned rows and
   release/status variants.
2. Appearance page and style picker selection states, including light, dark
   and custom accent.
3. Representative native detail pages, grouped rows and controls, with
   default, checked, disabled and focused states.
4. Search closed/open/results/empty states and a rebuilt view.
5. Form and modal surfaces with keyboard shown, plus enabled and disabled
   actions.
6. Player/lyrics state at rest and across line changes, including reduced
   motion.
7. Narrow viewport and large-font cases, RTL, landscape/tablet where supported,
   and representative long translations (Ukrainian, English, Russian and
   German).

Before treating any future image as a golden, record the exact app build
revision, test APK identity, emulator/device and Android version, viewport and
density, font scale, locale, orientation, theme/accent, UI state and capture
method. Use synthetic/local authorized data; keep credentials and personal
content out. Store source captures separately from reviewed normalized
goldens, and define crop/mask and pixel-difference tolerances so platform
rendering noise is explicit. A capture taken from a design mockup, or an
in-memory component bitmap, cannot substitute for a running screen capture.

## Migration gate

Use the existing Android component suite as the behavioral/rendering oracle
while the Rust boundary is still being evaluated. Do not claim whole-screen
visual equivalence from the current sources alone. Add a reviewed, reproducible
capture set and run it on the approved isolated test target before reporting
screen-level visual parity. Existing component tests can continue to catch
specific geometry, color and raster regressions, but their source presence is
not a test execution receipt.
