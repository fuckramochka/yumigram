# J06 — independent test-plan audit

**Status: plan audit only; no test or device run claimed.** Backlog J06 is `NOT_STARTED` and depends on E03, E06, and J03. Existing J06 documents provide useful matrices, but the required actual gesture replay, measured geometry, screen-reader, and reduced-motion receipts do not exist.

## Backlog coverage

| Backlog requirement | Existing source / QA evidence | Gap before execution or pass |
|---|---|---|
| Actual gesture replay | `motion-accessibility-qa.md`, `motion-accessibility-qa-matrix.md`, `native-gesture-acceptance.md` enumerate pointer, cancel, fling, visibility, resize, RTL and reduced-motion cases. `physics-replay-oracle.md` maps `ProfileGiftOrbit` and `ProfileGiftsView`; `Tools/standard-tests/check_yumior_depth_stage.py` extracts Yumior Stage methods. | Matrices are plans. Host/source harnesses do not dispatch real Android input. No Android instrumentation replay directly verifies ProfileGiftOrbit trajectories, hit/callback identity, or frame sequences. Yumior and ProfileGiftOrbit require separate traces/oracles. |
| Measured geometry | E03 provides source constants and deterministic fixture ideas; E06 design says current E05 candidate has only ring assignment/point projection, with no full solver or executed Java differential. | No executable ProfileGiftOrbit golden trace, complete Yumior source-equivalent contract, per-event expected values/tolerances, measured device trace, or approved candidate identity. E04/E05 measurement and oracle gaps remain. |
| Screen reader | `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md` defines component accessibility checks and clearly limits them; J06 docs require actual TalkBack/manual exploration. Existing test classes include Android component semantics/measurement checks. | No observed TalkBack utterance, focus traversal, selected/disabled announcement, gesture accessibility-action, or screen-reader receipt. Instrumentation semantics and screenshots cannot substitute for TalkBack. |
| Reduced motion | Profile source checks include `check_profile_v2_gift_reduced_motion.py`; Yumior source/host checks and acceptance documents cover reduced-motion contracts. | No run receipt on Android showing system/preference transitions during idle, active drag, release, hide/show, and detach. Need verify interaction remains usable and scheduled work/listeners retire. |
| Device / locale / visual configuration | J03 `device-locale-matrix.md` records flavor, locale, theme, RTL, font-scale and device axes to execute. The isolated app test module uses `afatDebug` and an AndroidJUnit runner. | J03 is inventory/design only: no device inventory or run receipts. Supported release variants and locale inclusion still need artifact confirmation. No J06 cell is verified by the existence of a test class. |

## Scope mismatch to resolve

Backlog E06 (`YUMIGRAM_RUST_BACKLOG.tsv:47`) is an owner-reviewed **Yumior** compute adapter. `profile-geometry-adapter-design.md` labels itself E06 but describes **ProfileGiftOrbit**. The J06 design and matrix cover both Yumior and Profile V2 gifts, and E03's `physics-replay-oracle.md` is specifically ProfileGiftOrbit. Before assigning or accepting J06 evidence, reconcile the E06 document/ID and record separate target surfaces, Java oracles, fixture IDs, and pass rows. Passing one surface cannot stand in for the other.

## Executable prerequisites

1. Freeze a J06 run manifest with exact source HEAD/tree, isolated app target/package, test APK and runner identity, device/API, density/refresh, locale/direction, font scale, theme, motion setting, and synthetic fixture revisions. Complete J03 inventory and identify approved disposable devices/emulators first.
2. For each target surface, create a deterministic replay fixture and invoke the owning Java implementation as oracle. Record per-event/frame state, hit ID, callback count, parent interception, final setting state and declared numeric tolerances. Cover E03's ProfileGiftOrbit-specific cases separately from Yumior Depth Orbit; do not reuse one engine's golden values for the other.
3. Add or identify isolated Android instrumentation entry points that dispatch real `MotionEvent`s to each target. Current Profile V2 row/action tests do not exercise ProfileGiftOrbit replay. Current Yumior host harness is not physical Android dispatch. Keep these tests in the disposable `TMessagesProj_AppTests` target and avoid signed-in routes or real account data.
4. For geometry, capture measured output from the Java baseline and the exact candidate revision using identical frame/input traces. Include 16/11/8 ms steps, dropped-frame gaps, resize, pointer changes/cancel, visibility/detach, RTL and reduced-motion transitions. If there is no candidate, mark differential geometry `NOT APPLICABLE` with the source-only goal stated; do not invent a Rust parity pass.
5. Run the isolated Android component suite, then manual TalkBack exploration on the identified Android build. Verify focus order, labels, selected/disabled state and actions under reduced motion, large font, RTL and actual gesture cancellation. Store logs/structured observations; screenshots only support visual layout and do not prove announcements/input ownership.
6. Preserve per-case `PASS` / `FAIL` / `NOT RUN`, command and exit code, fixture hash, environment, expected/observed values, and artifact paths. Any missing device, target-specific oracle, TalkBack session, or supported configuration remains `NOT RUN`; aggregate J06 cannot pass while an applicable row is missing.

## Existing runnable entry points and limits

- `Tools/standard-tests/run_yumior_depth_orbit.sh` and `check_yumior_depth_stage.py` are host-side Yumior checks; they do not satisfy Android dispatch, screen reader, or measured-device geometry.
- `Tools/profile-tests/check_profile_v2_gift_*.py` are source-pattern/helper audits, not numeric replay or device results.
- `Tools/android-smoke/run_picker_app_tests.sh --new-offline-avd '<installed supported image>' --yumior` is the guarded isolated Yumior component suite described by `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md`. Its allowlist does not establish ProfileGiftOrbit replay or TalkBack utterances. Run only after its documented SDK/image/setup prerequisites are met; this audit did not invoke it.
- J03's `device-locale-matrix.md` is a coverage inventory, not proof that the matrix has been populated or executed.

## Audit disposition

The existing plan covers the right broad dimensions but is not executable end to end without resolving the E06 target mismatch, adding surface-specific replay/oracle harnesses, and provisioning J03's isolated Android matrix plus actual TalkBack access. Keep J06 **NOT VERIFIED** until receipts satisfy all applicable backlog requirements. No test, device or accessibility pass is asserted here.
