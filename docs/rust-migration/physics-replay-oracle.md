# E03 — Profile gift orbit physics replay oracle

Read-only inventory from `ProfileGiftOrbit.java`, `ProfileGiftsView.java`, and current orbit/profile checks. This specifies source points and fixture cases; no production edit or runtime result is claimed.

## Source of truth and state

- Pure-ish state engine: `TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftOrbit.java`. State includes three `Ring`s; ordered `Satellite`s keyed by stable gift id/index; angle/speed; 3D offset and velocity; held/grow; presence/leaving; jelly; liquid pull; glow/liquid; launched; touch mode/holding/translation and direction/crowd/groove/throb.
- Android gesture/render owner: `ProfileGiftsView.java`. It maps MotionEvent pointer ownership into drag/spin/tap, clips and aligns gift positions, handles release/return, draws/sorts gifts, reduced motion, visibility and account-owner lifecycle. Keep renderer and Android event delivery outside a Rust oracle.
- Source ring tuples `(radius, tilt°, roll°, size)`: `(96,30,14,30)`, `(138,26,-10,26)`, `(176,22,6,22)` dp. `HELD_SCALE=2`, `MAX_SPEED=8`, reference spin radius 138, reach 1.1 radii, tap duration 0.5 s, presence stiffness 160 and damping 9.5.
- `step(rawDt, now, reduceMotion, pulse)` clamps dt to `[0,1/30]`; avoid stepping wall-clock or non-deterministic pulse in fixtures. Set fixed `now` and pulse to null/zero unless testing music coupling.
- Idle cruise is 0.35 rad/s; direction and shared groove affect movement. `damping(k)=2.2*sqrt(k)`. Ordinary springs use explicit Euler state updates; tests should compare source outputs with tolerances instead of assuming frame-rate-independent exactness.
- Step spring constants: grow `k=200`, damping 15 (reduced motion critical-ish); presence `k=160`, normal damping 9.5 for arrival/14 for leaving; held offset `k=260,c=26`, free return `k=90,c=9` (reduced motion uses `damping(k)`); jelly stiffness `170 - 35*ringIndex`, damping 12; beat ease tau .08 s, crowd/groove tau .4 s.
- Formation/collision are more involved: formation corrects orbit spacing/order; thrown (`launched`) gifts strike others with spring-like dents/offsets. Extract expected source constants from `formation()`, `strike()`, and `push()` when authoring numerical golden rows; do not duplicate guessed values.
- Gesture constants in `ProfileGiftsView`: pointer `activePointerId`, `gestureOwned/gestureDragged`, `spinGesture`, `pressedGift`; drag velocity uses raw pointer delta over `max(.001, event dt)`, while render position is edge-softened. Spin fling clamps to ±8 using `-fingerVelocityX/dp(138)`. On up a non-drag tap invokes gift click; drag aligns to front orbit and begins return. Pointer loss/cancel/detach/hidden/reduced-motion/owner retirement must clear transient ownership safely.

## Deterministic replay cases

Represent a trace as initial dimensions/center/scale, ordered gift IDs, reduced-motion flag, then timestamped commands (`step`, `down(pointer,id,x,y)`, `move`, `pointer-up`, `up`, `cancel`, resize, visibility, owner-retire). Record after each event: selected/held ID, touch mode, ring/index, angle, x/y/z, speed, offsets/velocities, grow, presence, launched, draw order, event result and callback count. Keep float tolerances explicit and preserve source units (dp, seconds, radians).

1. Empty/one/multiple gift formation (including 3 rings and uneven last ring); insertion, stable-ID reorder, removal/leaving, no duplicate identity and deterministic sort.
2. Idle 30/60/90/120 Hz for 2 s: bounded dt, expected cruise angle and stable formation. Zero, negative, NaN, infinity and very long gap inputs; no unbounded displacement.
3. Begin/hold/drag/release: held angle behavior, scale/grow, edge-softening, no teleport on release, settling back to ring, launch and neighbor collision response.
4. Global ring spin and fling: direction, clamp, decay, reformation and no selection change from inertial motion.
5. Tap duration boundary (below/above 0.5 s), hit-radius boundary (around 1.1 radii), overlapping depth/draw order, exact callback once.
6. Pointer switch and missing active pointer; secondary pointer-up; ACTION_CANCEL; parent interception; detach/hidden mid-gesture; each retires the correct state and releases interception.
7. Reduced motion enabled before/during hold/release: first step including dt=0 settles springs as specified by `settleReducedProfileV2Motion` in the Android view; direct drag still follows the pointer. Toggle off/on and ensure no stale fling.
8. Resize and bounds changes during each transient state; clamp and return without invalid coordinates.
9. Pulse absent/zero and synthetic fixed beat/bass/energy: groove/throb/glow/liquid changes, ripple determinism, silence convergence.
10. Owner/account retirement and async/list mutation during gesture: no old owner callbacks, cross-account gift reuse, stale animation or callback after destroy.

## Existing test inventory

- Executable Java audit: `Tools/standard-tests/OrbitPhysicsAudit.java` (targets `YumiorOrbitPhysics`, the Yumior bubbles engine; useful precedent for frequency/settlement/gesture/collision tests, not an oracle for `ProfileGiftOrbit`).
- `Tools/standard-tests/OrbitGestureAudit.java`, `OrbitSessionAudit.java`, `YumiorOrbitPhysicsCheck.java`, `run_yumior_depth_orbit.sh` also target Yumior orbit/session surfaces; do not count them as Profile gift physics coverage.
- Static checks in `Tools/profile-tests/`: `check_profile_v2_gift_reduced_motion.py`, `...gesture_lifecycle.py`, `...drag_velocity.py`, `...held_phase.py`, `...backward_progress.py`, `...liquid_clock.py`, `...motion_wake.py`, `...owner_retirement.py`, `...identity.py`, `...visibility.py`, `...hit_geometry.py`, `...hit_depth.py`, plus render/allocation/layer tests. These inspect source patterns and do not provide numeric replay trajectories.
- Existing Android Profile V2 tests cover action/header/row/cell surfaces; no discovered instrumented replay fixture directly proves `ProfileGiftOrbit` trajectories on device.

## Oracle construction / gaps

Build fixtures by invoking the current Java `ProfileGiftOrbit` itself in a deterministic JVM harness (or package-private adapter in test-only source), with fixed pulse/time and controlled step timestamps. Serialize snapshots to golden JSON/TSV. For a future Rust candidate, run the identical inputs through Java and Rust and compare every state field after every event; explicitly normalize only documented non-contractual render fields. Add property checks for finite/bounded state and exact stable IDs, and Android instrumentation for actual MotionEvent/cancel/accessibility/reduced-motion routes. This document does not claim those fixtures exist yet.

Important unresolved inputs: exact full values/branches in `formation`, `strike`, collision `push`, ring-point geometry, satellite insertion/removal seed/angle; event state machine and cancel handling in full `onTouchEvent`; lifecycle paths that trigger visibility/reduced-motion settling. Extract them directly before producing goldens. Existing Yumior orbit audit must not be substituted for this gift-orbit oracle.
