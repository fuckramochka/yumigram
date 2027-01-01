# J06 — motion and accessibility QA design

Status: test design and source map only. No device is attached (`adb devices -l` was empty in the previous C04 probe). No gesture, TalkBack, screenshot or runtime result is claimed. J06 depends on E03/E06/J03; E06 implementation and J03 physical matrix execution are still gates.

## Source of expected behavior

- Masterplan §10.3 requires deterministic replay at 16/11/8 ms frame intervals and dropped frames; down/move/up, pointer switch, cancel, long press, horizontal fling, vertical pull, collision, resize, interruption, visibility, reduced motion and RTL. Compare phase, pose, depth, scale, contour, displacement, settle time, click target and setting state.
- `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md` defines isolated Android test constraints, narrow/large-font/RTL checks, actual Android measuring/accessibility state, TalkBack and manual phone limits. It explicitly states component tests do not prove TalkBack utterances, GPU rendering or signed-in navigation.
- `docs/rust-migration/physics-replay-oracle.md` is the current E03 source map. It notes that Yumior orbit audits and `ProfileGiftOrbit` are different engines; do not use one as an oracle for the other.

## Existing checks and what they cover

| Existing check | Evidence it can provide | Gap for J06 |
|---|---|---|
| `Tools/standard-tests/OrbitGestureAudit.java` | Host-side deterministic gesture/session rules | Does not dispatch Android touch events or validate screen-reader semantics |
| `Tools/standard-tests/OrbitPhysicsAudit.java`, `YumiorOrbitPhysicsCheck.java` | Yumior orbit math/reference checks | Not a `ProfileGiftOrbit` oracle; no live frame scheduler/GPU |
| `Tools/standard-tests/check_yumior_depth_orbit_session.py` | Source/host session lifecycle guardrails | Not physical touch, rendering or TalkBack |
| `Tools/standard-tests/check_yumior_studio_gesture.py` | Studio gesture source contract | Does not prove profile gift hit targets or cancel behavior on Android |
| `Tools/standard-tests/check_yumior_detail_accessibility.py` | Detail-row source/accessibility contract | Does not prove TalkBack utterances or orbit gestures |
| Android `TMessagesProj_AppTests` classes for Profile V2 row measurement/action input and Yumior RTL rows | Actual Android component measurement/input/RTL when run in its isolated test app | Source presence alone is not a run receipt; suite docs limit TalkBack/GPU/navigation claims |
| `Tools/standard-tests/run_yumior_depth_orbit.sh` | Existing host audit entry point | Must inspect output and exact test set; not device acceptance |

## Replay matrix to implement in isolated Android acceptance

| Case | Input | Assertions |
|---|---|---|
| Normal motion | Frame steps 16, 11 and 8 ms; down/move/up at fixed coordinates | Java and candidate pose/phase/scale/contour and selected target match documented tolerance |
| Frame loss | Reproducible long frame gaps and skipped frames | No unbounded jump; settling and final state match Java reference |
| Pointer lifecycle | Pointer ID switch, cancel, long press, horizontal fling, vertical pull | Same gesture ownership and final selection/state; cancel never synthesizes a click |
| Collision/resize | Bubble collision followed by size change | Same collision response, depth, displacement and settle duration |
| Visibility interruption | Hide/show or recreate while motion is active | No stale callback, duplicate motion, lost selection or hidden continuous work |
| Reduced motion | Supported reduced-motion preference on/off | Exact Java preference behavior; no unrequested animation or disabled interaction |
| RTL | Same scripted geometry with Android layout direction RTL/LTR | Native hit target and visual placement match Java; no mirrored semantic order unless existing contract says so |
| Accessibility | TalkBack focus/action, labels, selected/disabled state, large font | Every control remains reachable and correctly announced; motion does not steal focus or replace click action |
| Narrow/large font | 320 dp where available, 2x font and longest supported labels | No clipped controls or hit targets; row measurements match established Android acceptance |

Replay should record exact source/candidate revision, device/API, density, font scale, locale, theme, RTL, motion preference, frame sequence and input coordinates. Compare Java output and candidate output per frame, plus click target and resulting setting state. Keep physics comparisons separate from screenshot antialiasing and TalkBack checks.

## Gate and limits

1. Freeze exact Java formulas and constants from the current source and establish a test-only Java oracle before port comparisons. No guessed constants.
2. Run host audits and isolated Android component tests, retaining exact command/output. Then run the scripted gesture matrix on a disposable approved emulator/device; source audit alone is insufficient.
3. Verify TalkBack with actual Android accessibility services and manual exploration; instrumentation semantics are supporting evidence only.
4. C08 profiling and C01 protocol are needed before claiming a performance gain. J06 proves interaction/accessibility parity, not speed.

Current blockers: no attached device, no confirmed exact `ProfileGiftOrbit` golden trace, and no E06 bridge to compare. Leave those cells unverified until their evidence exists.
