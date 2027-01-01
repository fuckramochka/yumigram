# E06 adapter evidence audit

**Disposition: NOT READY / NOT IMPLEMENTED.** This audit records source and plan evidence only. No adapter or app wiring was added.

## Required versus present

Backlog E06 requires an owner-reviewed Yumior compute adapter with one batch call, source-equivalent motion, and a fallback. The design proposes that boundary, but no approved ABI, Android facade, CMake/JNI wiring, or runtime call exists. Design text is not integration evidence.

E05 is still narrower than its backlog contract (“pose/phase/settling verified against Java”). `yumi-core/src/geometry.rs` currently implements three ring constants, gift-to-ring assignment, and ring-point projection. Its two focused Rust tests cover assignment and finite/cardinal projections. It does not implement or differentially verify the full `ProfileGiftOrbit` motion state: formation, strike/push, spring stepping/settling, insertion/removal, collision response, or complete per-gift outputs. No executed Java oracle or replay comparison is recorded.

E04/C08 also provide no device trace demonstrating that orbit geometry is a material hot path. A bridge's snapshot creation, JNI conversion, and whole-frame cost therefore cannot be justified yet.

## Safe boundary if reopened

Keep `ProfileGiftsView`, `ProfileGiftOrbit`, `Gift` ownership, gestures, rendering, accessibility, callbacks, and the default behavior in Java. A future adapter may only receive one immutable, bounded primitive batch and return a complete validated result; Java must reject stale owner/generation, count/order mismatches, invalid coordinates, and any failed/partial output, then run the Java oracle. Never call JNI once per gift. Do not pass Android objects or callbacks across the boundary.

## Evidence needed to pass E06

1. Complete E05 semantics and compare each output field after deterministic Java/Rust replays covering insertion/removal, ring reordering, multiple step rates, strikes/collisions, and reduced motion.
2. Capture E04/C08 physical-device traces showing a material orbit cost, then measure the whole path including snapshot and bridge overhead with repeated AB/BA runs.
3. Review a concrete A06-compatible ABI and bounds/failure behavior; verify invalid lengths, overflow, and short output buffers.
4. Pass E07/J06 gesture, lifecycle, RTL, accessibility, reduced-motion, and visual replay checks before enabling any flag. Preserve Java fallback.

Until those receipts exist, E06 remains a design candidate only. No legacy code is eligible for retirement and no production behavior should switch.
