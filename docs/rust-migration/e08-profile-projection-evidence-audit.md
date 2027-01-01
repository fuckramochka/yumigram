# E08 — profile projection evidence audit

Status: **source audit only; NOT VERIFIED**. E08 asks for a pure projection audit that keeps server values intact and recommends porting only measurable kernels. The current materials do not establish a measured hotspot or a source-equivalent projection.

## Evidence reviewed

- `YUMIGRAM_RUST_BACKLOG.tsv` defines E08 as reading `ProfileActivity2` and `ProfileGiftsView`, then writing a plan; its acceptance condition is to preserve native server values and advocate a port only for measurable kernels.
- `profile-projection-audit.md` identifies `ProfileActivity2` as the owner of profile UI, account/network callbacks, localization, layout and display state. It identifies `ProfileGiftsView.prepareGiftFrames()` as mixing mutable `Gift` state, animation, interaction, layout and rendering-facing fields. The nearby orbit formulas are possible candidates, but their full inputs, clamping, ordering and output semantics have not been isolated.
- `profile-candidate-slice.md` explicitly defers a candidate because no source-equivalent measured path exists. `orbit-profile-timing-capture.md` is a capture recipe, with no device trace, Macrobenchmark result or numeric timing.
- E02 is a static capability/ownership inventory. E04 is a static hot-path audit. Neither supplies a profile-specific frame/allocation trace. Existing narrow helper checks do not establish Java parity for gift-frame projection.

## Missing evidence

1. Call/data-flow trace for `prepareGiftFrames()`, its callers, and all fields read or written, including interaction and lifecycle inputs.
2. Immutable Java oracle and synthetic snapshots spanning gift count, open/expand states, tilt/roll, held/dragged state, clipping/drop, dimensions and stable order.
3. Differential Rust-versus-Java results: numeric tolerances justified from Java float behavior; exact checks for discrete order and visibility. No such profile projection differential is recorded.
4. Physical-device profile trace identifying a material cost in a fixed scenario, with raw trace/sample hashes, repeated-run variance, frame metrics, method CPU, allocations/GC and full C08 receipt. No hotspot is measured.
5. If those gates support extraction, a batched snapshot/result boundary and proof that hit testing, rendering and lifecycle invalidation stay consistent.

## Disposition

Keep the current Java/Android profile and gift paths authoritative. Do not infer a performance benefit from the existence of formulas or from unrelated orbit tests. E08 remains **NOT VERIFIED**; E09 has no justified candidate until C08 measures a material profile cost and a Java oracle establishes exact projection semantics. No source code or tests were changed or run for this audit.
