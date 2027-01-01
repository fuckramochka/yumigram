# J06 — Yumior visual evidence crosswalk

**Status: source crosswalk only. No screenshot, emulator, device, TalkBack, or
J06 execution is claimed.** This maps the visual requirements in
`TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md` and E01 to source-level suites
and the artifacts still needed for reviewable J06 visual evidence.

J06 also requires motion, touch ownership, accessibility and reduced-motion
receipts. A visual capture can support layout comparison, but cannot establish
gesture ownership, spoken announcements, state mutation, or performance. Keep
these visual artifacts tied to the same candidate identity and test session as
the corresponding J06 receipts.

## Area-by-area crosswalk

| Visual area | Existing source coverage | Artifacts needed for acceptance | Current state |
| --- | --- | --- | --- |
| Yumior hub, top viewport (acceptance A) | `YumiorHeaderRenderingTest` checks opaque header/list viewport geometry and sampled header pixels. `YumiorDashboardRtlRowsTest` checks physical/locale ordering of dashboard metadata and pinned rows. | Baseline and candidate running-app captures at the top of the hub; same viewport, insets and state. Add a geometry record for toolbar/content bounds, first row and overlap/spacing criteria. | Component assertions exist; no whole-screen capture or run receipt. |
| Hub scroll and system rows (acceptance B) | `YumiorDashboardRtlRowsTest`, `YumiorNativeGroupedRowsTest` and `YumiorStatusRenderingTest` cover selected row order, row surfaces and status rendering. | Matched captures at the system-row scroll position and after returning to top. Include a structured observation of top/bottom reserves, scrollbar edge and row positions before/after a genuine status change. | No running-app capture or async state receipt. |
| Six built-in detail pages | `YumiorNativeControlsTest`, `YumiorNativeGroupedRowsTest`, `YumiorNativeGraySectionTest`, `YumiorNativeFormsTest` and related class tests exercise reusable components, not all six page compositions. | One top and one representative scrolled capture per detail page, with page/route ID and expected state. Include any page-specific empty, enabled, checked and disabled state that changes its visible composition. | Pages are not covered by a complete capture set or per-page receipt. |
| Appearance/style picker and studio (acceptance C) | `YumiorAppearanceContrastTest`, `YumiorNativeWheelControlsTest`, `YumiorPreviewDirectionTest`; `YumiStylePickerRenderingTest` paints four picker cards to software Canvas; `YumiStyleStudioLayoutTest` covers Studio layout. | Running-app captures of picker default/selected states and Studio, for light, dark and custom accent. Record cancel/apply state and demonstrate preview does not apply until the accepted action. If using the optional picker export, retain all eight offscreen PNGs and their hashes as component diagnostics alongside full-screen captures. | Component and offscreen render assertions are present in source; no whole-screen capture, exported PNG set, or test execution receipt. |
| Narrow viewport, large font and translations (acceptance D) | `YumiorNativeControlsTest`, `YumiorNativeFormsTest`, `YumiorNativeGroupedRowsTest`, `YumiorNativeGraySectionTest` and `YumiorNativeWheelControlsTest` include selected width/font/RTL cases. `device-locale-matrix.md` defines broader axes. | Matched captures and geometry/overflow notes at normal and narrow widths, default and large font, for uk/en/ru/de; identify the longest labels used. Add RTL and orientation captures where applicable, plus device/API/density and app/system font settings. | Selected component cases are source-defined; full app locale/device matrix has no receipts. |
| Theme, contrast and selected control states (acceptance E) | `YumiorNativeControlsTest`, `YumiorAppearanceContrastTest`, `YumiorDisabledRowsTest`, `YumiorFormActionStatesTest`, and raster checks in grouped row/status tests. | Same-page baseline/candidate captures for light, dark and custom accent, with default/checked/disabled/focused control states where applicable. Attach contrast measurements and the source state fixture IDs; document any platform-dependent pixels masked from comparison. | Selected component pixel/contrast assertions exist in source; no complete theme run or golden images. |
| Search open/results/empty/rebuild (acceptance F) | Host source checks include `Tools/check_yumior_search_rebuild.py`, `Tools/check_yumior_search_sections.py` and `Tools/check_yumior_search_empty_transliteration.py`. The native Yumior suite does not provide a whole-screen search-state golden. | Running-app captures of closed, open, representative results, empty result and post-rebuild states; exact synthetic query and expected highlighted row. Add a structured check for toolbar boundary, filter persistence/clearing and saved filters/favorites. | Host/source checks only; no device search captures or receipt. |
| Forms, modal and keyboard (acceptance G) | `YumiorNativeFormsTest` draws synthetic form/modal views at constrained viewport, large text and RTL. `YumiorFormActionStatesTest` checks action roles/state pixels. | Running-app captures of form with keyboard hidden and visible, modal content/actions, enabled and disabled action states, and canceled form after dismissal. Include reachable-control bounds and an explicit no-save result from synthetic data. | Component tests exist in source; keyboard/window and cancel flow have no running-app receipt. |
| Lyrics player and motion (acceptance H) | `TMessagesProj_AppTests` status/progress tests cover update/status raster, not lyric playback. Host checks in `Tools/player-tests/` cover selected ownership and playback state; `motion-accessibility-qa*.md` documents motion requirements. | Captures at rest and during two line changes from an authorized local synthetic/test track, before/after animation with motion setting recorded. Include line transition timestamps or frame sequence, visible control state and reduced-motion observation. Keep track metadata/audio private. | No paired player capture or playback/motion receipt. |
| Yumior Depth Orbit | `Tools/standard-tests/check_yumior_depth_stage.py`, `run_yumior_depth_orbit.sh` and `YumiorOrbitPhysicsCheck.java` provide selected host/synthetic source coverage. | Deterministic same-input baseline/candidate replay artifact: fixture hash, per-frame pose/phase, target identity, cancel/pointer transfer, resize/visibility and reduced-motion cases. Add running-app captures at named key frames only as visual support; retain numeric diff/tolerance and touch outcome separately. | Source harnesses exist; no Android replay or paired candidate receipt. |
| ProfileGiftOrbit (separate J06 surface) | `physics-replay-oracle.md` and profile test sources describe this surface; it is not the Yumior Depth Orbit. Existing profile helper/source checks are not a full Java replay oracle. | Separate ProfileGiftOrbit Java oracle and deterministic replay fixtures, per-event/frame numeric outputs, hit target, touch/cancel result, and matched running-app captures for reviewed key frames. Give this surface its own manifest rows and hashes. | Oracle/replay gap remains; Yumior artifacts cannot substitute. |
| Header, direction, orientation and screen edges | `YumiorHeaderRenderingTest` exercises selected opaque-header/RTL scrollbar geometry. `YumiorPreviewDirectionTest` and row tests exercise component ordering. | Capture both LTR and RTL with exact app locale/direction, portrait and applicable landscape/tablet sizes. Record system bars, safe content bounds, scrollbar edge and measured header/list rectangles. | Selected source assertions only; no orientation matrix receipt. |
| TalkBack and accessibility presentation | Native controls, rows and form tests check accessibility node properties and selected semantics. `YUMIOR_ACCEPTANCE.md` explicitly says instrumentation does not prove TalkBack utterances. | Manual TalkBack run log with device/API/build identity, route, focus order, actual label/role/state/action announcements, selected and disabled states, and gesture accessibility actions. Keep screenshots as supplementary layout evidence only. | No observed TalkBack receipt. |

## Common artifact bundle

For each visual row, create one manifest entry that links baseline and
candidate evidence. The bundle should contain:

1. Exact source HEAD/tree and candidate identity; target package, test APK and
   runner APK SHA-256, version and signer certificate digest.
2. Device/emulator model, Android/API/build, ABI, density, refresh rate,
   viewport, system/app font scale, locale and direction, orientation, theme
   and accent, reduced-motion setting, and synthetic fixture revision/hash.
3. Original lossless captures of the running application at named route/state
   checkpoints, with matching baseline/candidate viewport and state. Record
   capture mechanism and timestamps; do not call offscreen component bitmaps
   whole-screen screenshots.
4. A geometry/overflow observation for each screen: content/header bounds,
   visible labels, clipped/overlapped controls, relevant touch bounds and
   changed row positions. Include explicit pass/fail/not-run per criterion.
5. A reviewed diff artifact: normalized copies, declared crop/mask, tool and
   version, threshold/tolerance and rationale, plus unmodified source images.
6. Separate input/accessibility receipts: replay fixture hash and observed
   events/results, reduced-motion state, and actual TalkBack observations.
   These must not be inferred from screenshot similarity.

Store a reviewed reference image only after a named baseline build and its
manifest are approved. The existing optional eight-image picker export is a
useful component diagnostic but has no baseline comparison and covers neither
the live hub nor full-screen routes.

## Gate

All rows above remain **NOT RUN** until their artifacts are attached to an
actual isolated Android execution for the exact candidate. Source test
presence, concept boards, scripted source checks and selected in-memory pixel
assertions can guide the review but cannot close J06 visual acceptance. Keep
ProfileGiftOrbit and Yumior Depth Orbit as separate evidence tracks, and keep
visual comparison separate from gesture, TalkBack and performance claims.

## Sources crosswalked

- `docs/rust-migration/yumior-visual-baseline.md` (E01)
- `docs/rust-migration/j06-test-plan-audit.md`,
  `motion-accessibility-qa-matrix.md`, `motion-accessibility-qa.md`
- `docs/rust-migration/device-locale-matrix.md` (J03)
- `docs/rust-migration/visual-acceptance-e10-crosswalk.md` (E10)
- `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md` and `STYLE_PICKER_SMOKE.md`
- `Tools/android-smoke/check_yumior_device_suite.py` and
  `run_picker_app_tests.sh`
- `Tools/player-tests/`, `Tools/standard-tests/` and `Tools/profile-tests/`
