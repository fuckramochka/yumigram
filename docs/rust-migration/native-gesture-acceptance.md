# E07 — Native gesture acceptance plan

Status: acceptance design only. No new test was run and no attached-device result is claimed. The currently available gesture harness targets Yumior's `YumiorDepthOrbitView.Stage`, not the separate `ProfileGiftOrbit` engine.

## Source map

- `TMessagesProj/src/main/java/org/telegram/ui/Components/yumior/YumiorDepthOrbitView.java`: `Stage.onTouchEvent`, `cancelGesture`, parent interception, visibility and motion policy.
- `.../YumiorOrbitGesture.java` and `.../YumiorOrbitPhysics.java`: gesture ownership/state and deterministic physics used by the current host harness.
- `Tools/standard-tests/check_yumior_depth_stage.py`: extracts actual Stage input/lifecycle methods and compiles them against synthetic Android stubs. It covers tap vs drag, action threshold, pointer/cancel and invalidation gates, visibility, reduced motion and retirement.
- `Tools/standard-tests/OrbitGestureAudit.java`, `OrbitSessionAudit.java`, `OrbitPhysicsAudit.java`, `YumiorOrbitPhysicsCheck.java`, and `run_yumior_depth_orbit.sh`: host audits for Yumior gesture/session/physics. Inspect their exact output and scope; they do not prove Android dispatch or screen-reader behavior.
- `TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java` and `ProfileGiftOrbit.java`: distinct profile-gift interaction/physics path. Use `docs/rust-migration/physics-replay-oracle.md` and the J06 matrices for its separate oracle; do not substitute Yumior results.

## Acceptance cases

1. **Hit and action identity:** tap each target, overlapping/depth-near targets, disabled/actionless target, blank area. Selection and callback must identify the same Java target and occur at most once.
2. **Gesture ownership:** DOWN/MOVE/UP, vertical pull, horizontal drag/fling, long press, pointer switch, secondary pointer up, missing active pointer and ACTION_CANCEL. Assert parent interception ownership and retirement match Java; CANCEL must not synthesize a click/action.
3. **Threshold/retraction:** move just below/at/above thresholds; cross then retreat; release with threshold reached only on final UP. Compare exact callback and final selected/toggle state.
4. **Invalidation/lifecycle:** hide/show, detach/recreate, host deactivation, reduced-motion toggle, item-list generation change and callback-induced replacement during an active gesture. Old owners must release held bodies and interception and must not commit stale callbacks.
5. **Physics coupling:** compare geometry/hit target after deterministic frame sequences (16, 11, 8 ms and dropped-frame gaps), collision, resize and fling. Use the exact owning engine's Java oracle, state snapshot and documented numeric tolerances; no hand-entered expected constants.
6. **Accessibility/visual configuration:** LTR/RTL, themes, narrow width, large font, reduced motion, focus and TalkBack actions. Physical service/manual exploration is required for utterance and focus claims.

## Evidence to capture

Record exact source/candidate revisions, command and exit code, device/API (or host/JDK), density, locale, theme, font scale, RTL, motion setting, frame timestamps and input coordinates. Compare Java/candidate state per event/frame (hit ID, phase, pose, scale/depth as applicable, held/settled state, interception, callback count and final setting). Keep screenshot/render tolerance and TalkBack results separate from pure geometry parity.

## Gates and limits

- First run existing host audits and `check_yumior_depth_stage.py`; they are evidence for Yumior's extracted Java methods only.
- For Profile gifts, first complete exact `ProfileGiftOrbit` Java golden replay coverage; current E05 only assigns rings/projects points, and E06 is a design, not a bridge.
- Then run isolated Android dispatch/instrumentation on a disposable device and the J03 matrix, followed by manual TalkBack checks. No connected ADB device was observed in the prior C04 probe.
- E07 cannot pass on source inventory, the Stage host harness, or a test plan alone. This file reports no runtime acceptance or performance gain.
