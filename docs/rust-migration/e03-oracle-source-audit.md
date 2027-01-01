# E03 — ProfileGiftOrbit oracle source audit

**Disposition: source map reviewed; executable golden oracle NOT BUILT.** This review checks `physics-replay-oracle.md` against the current Java source. It does not run tests or establish device behavior.

## Source ownership and reachable hooks

- The numeric engine is `TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftOrbit.java`. Its live Android caller is `TelegramProfileGiftsView.java` (including `setIds`, `step`, hit/grab/spin/drag/release/cancel). Keep Android MotionEvent dispatch, rendering, callback count, visibility and account lifecycle as separate wrapper-level assertions.
- `ProfileGiftsView.java` also has a gift-orbit feature gate, but it has a different frame-preparation implementation. Do not treat its `settleReducedProfileV2Motion` or static extracted checks as direct tests of `ProfileGiftOrbit` state transitions.
- Public entry points support a replay driver: `setIds`, `find`, `step`, `hit`, `grab`, `startSpin`, `drag`, `release`, `cancelTouch`, plus `hasTouch`, `holding`, and `isSpinning`. `Satellite` exposes selected public outputs, while many state fields and the `ringIndex` helper/constructor remain package-private. Put a Java fixture adapter in `org.telegram.ui.Stars` or add test-only snapshots to expose internal trajectory fields without making production API broad.

## Source facts confirmed

- Ring tuples, `HELD_SCALE=2`, `MAX_SPEED=8`, `REFERENCE=138`, `REACH=1.1`, `TAP_DURATION=.5`, and presence stiffness/damping match the E03 inventory.
- `step` clamps raw delta to `[0, 1/30]`, calculates formation before per-satellite updates, uses explicit Euler springs, removes leaving satellites below presence `.02`, applies strike, then updates velocity/liquid/pop radius. Zero or negative dt does not advance these springs; NaN is not sanitized by `Math.min/Math.max` and should be tested as an edge case rather than assumed safe.
- Ordinary constants match the source: grow `k=200,c=15`; arrival `160,9.5`; leaving `160,14`; held/free offsets `260,26` and `90,9`; jelly stiffness `170 - 35*ringIndex`, damping 12; pulse easing `.08s`; crowd and groove easing `.4s`. Reduced motion swaps the relevant spring damping for `2.2*sqrt(k)`; it does not call the separate `ProfileGiftsView` settle helper.
- `setIds` retains existing satellites by ID and updates their index; missing IDs are marked leaving. New ID angles derive from the first retained angle or `.6`, with every third item offset by π from the prior same-ring item when available. Duplicate IDs are effectively represented once (the first position wins). Formation sorts by wrapped angle and computes circular phase/spacing; strike uses pair overlap/depth, avatar overlap, spring pushes, and smoothed dents as implemented in `formation`, `strike`, and `push`.
- `hit` rejects leaving/low-presence/out-of-reach rows, masks negative-z rows when touch is over the avatar, and chooses the highest-z eligible satellite. `release` projects finger velocity on the local tangent, caps tangent speed at ±8 and residual flight speed at 1500 dp/s; spin speed is `-vx/(138*scale)` capped at ±8. Tap requires both duration `<.5s` and translation `<8dp`.

## Determinism gaps in the current oracle plan

- `step` accepts a `ProfileMusicPulseSource`, not a pulse value/interface. `ProfileMusicPulseSource.TAP` and its `on` and `music` fields are public/mutable, so basic on/beat/bass/energy inputs can be set in a same-process fixture. But `ripple()` uses the source's analyzed beat history; no explicit deterministic ripple-history injection hook was found. Pulse-free cases can pass `null`; music-ripple cases need a narrow test seam or an explicitly controlled source fixture.
- `now` affects pop timing (`now - s.pop`); fixture traces must pin it. Initial scale/center/bounds and `avatarRadius` are public fields. Package-private fields still need a same-package snapshot adapter for complete state comparison.
- ProfileGiftOrbit numerical replay does not prove wrapper callback behavior or real Android pointer ownership. Existing `Tools/profile-tests` checks are mostly static/extracted checks for `ProfileGiftsView`; the Yumior `OrbitPhysicsAudit` targets a separate engine. No discovered executed fixture invokes `ProfileGiftOrbit` for before/after numeric trajectories, and no instrumentation replay receipt is present.
- The E03 phrase “dt=0 settles” applies to the separate `ProfileGiftsView` reduced-motion helper, not this engine: `ProfileGiftOrbit.step(0,...)` leaves its spring state unchanged. For a `ProfileGiftOrbit` oracle, assert that distinction and separately test the production caller's reduced-motion handling.

## Required next evidence

Create a same-package deterministic Java driver around the current class, capture snapshots before and after each command, and keep fixtures for identity/formation, dt edge cases, hold/spin/throw/cancel, hit/depth, collision, reduced motion, and controlled pulse input. Then add paired Rust comparisons only for candidate fields, with tolerances justified per field. Android instrumentation is still needed for actual pointer dispatch, wrapper callbacks, accessibility, and lifecycle. Until these artifacts exist, E03 remains an oracle specification, not parity proof.
