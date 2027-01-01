# E05 — target and parity entry criteria

**Disposition: implementation entry blocked pending target decision and oracle evidence.** This checklist records prerequisites only; it does not choose a target.

## Resolve the target first

- [ ] Backlog owner names the exact Java surface E05 is meant to reproduce: `ProfileGiftOrbit` (profile gifts) or `YumiorOrbitPhysics` (Yumior Depth Orbit), or explicitly splits them into separate tickets.
- [ ] Acceptance states which observable behavior is in scope: geometry only, complete physics state, gestures, rendering order, lifecycle, or some named subset.
- [ ] Owner records the source path/revision and caller for that target, plus which existing Java path remains authoritative during migration.
- [ ] E06 adapter target is aligned to the same surface; the present E06 wording and candidate references do not establish that alignment.

## Freeze the Java oracle contract

- [ ] Extract a deterministic same-package Java harness for the chosen engine. It records source revision, adapter revision, units, initial state, ordered commands, and state after each command/frame.
- [ ] Freeze input/state schema and exact field list before implementing Rust. For ProfileGiftOrbit, see `e03-replay-record-schema.md` and `e05-solver-parity-matrix.md`; do not treat them as evidence that the harness exists.
- [ ] Control time and every external input. For profile gift music cases, either inject deterministic ripple samples through a test seam or exclude ripple-dependent cases and state that limit.
- [ ] Capture Java golden traces for normal trajectories and boundaries: counts/identity changes, formation, dt clamps, reduced motion, gestures, return/settling, collision, pulse, and any agreed rendering outputs.
- [ ] Compare against Java first and review each golden with the Java owner. Static constant matches or hand-calculated points do not close the oracle gate.

## Rust implementation entry gates

- [ ] Complete target-specific parity inventory with explicit in-scope and excluded behaviors.
- [ ] Identify a pure state/input/output boundary and keep Android pointer dispatch, view lifecycle, account ownership, and rendering in their existing owners unless separately approved.
- [ ] Implement only after Java goldens and comparison tolerances are fixed. Preserve exact integer/identity/event/order behavior; justify any float tolerance by field.
- [ ] Run the same replay records through Java and Rust and compare every checkpoint. Record source revision, toolchain, command, raw result, and artifact digest.
- [ ] Require zero unexplained mismatches on the agreed corpus; classify any deliberate deviation and obtain owner disposition before integration.
- [ ] Gate adapter/JNI integration on ABI review, fallback behavior for recoverable failures, and a candidate-bound device receipt for any acceptance criteria involving actual UI behavior.

## Current candidate status

`yumi-core/src/geometry.rs` currently has ring constants, ring assignment, and a stateless point projection for ProfileGiftOrbit-shaped geometry. It has no full solver state machine or Java differential. `YumiorOrbitPhysics` is a separate implementation with distinct state and behavior. Neither fact resolves the target decision. No oracle, golden, Rust parity result, adapter integration, or device evidence is claimed by this checklist.
