# E05 — Geometry candidate boundary audit

**Disposition: PARTIAL / NOT VERIFIED.** This is a read-only comparison; no tests were run and no Android behavior is changed.

## Implemented in `yumi-core/src/geometry.rs`

- Three ring constants match `ProfileGiftOrbit.RINGS` numerically: `(96,30°,14°,30)`, `(138,26°,-10°,26)`, `(176,22°,6°,22)`.
- `ring_index(gift)` matches Java's index-to-ring mapping for all integer indices (`gift % 3`: middle, inner, outer).
- `ring_point` uses the same trigonometric projection and screen-y-down convention as Java `ProfileGiftOrbit.ringPoint`: scales radius, applies tilt, rotates by roll, and returns center-relative x/y plus z.
- Two Rust unit tests cover ring assignment on six indices and finite/cardinal projection properties. These tests do not compare output against Java.

## Missing for the E05 acceptance

Backlog E05 requires **pose/phase/settling verified against Java**. The candidate has no state machine, phase, integration step, spring settling, or pose output beyond one stateless ring point. It does not model Java `ProfileGiftOrbit`'s `Satellite` state, `step` dt clamp and motion, `formation`, speed correction/clamp, grow/presence/offset springs, reduced-motion damping, strike/collision, launch return, or add/remove identity behavior. Nor does it model `ProfileGiftsView` gesture/lifecycle inputs. The Java oracle also includes float/double boundary and ordering semantics that the two Rust property-style checks do not establish.

`docs/rust-migration/physics-replay-oracle.md` already specifies deterministic event traces and the missing golden trajectory cases. No executable Java-to-Rust differential harness or golden pose/phase/settling receipts were found in this candidate. Therefore the source-equivalent solver and required verification remain outstanding.

## Scope note

The current module comments identify this as a **profile gift orbit** candidate, while E06's backlog acceptance names a **Yumior compute adapter**. The masterplan treats Yumior Depth Orbit and ProfileGiftsView/ProfileGiftOrbit as distinct reference surfaces. Resolve the intended E05/E06 target explicitly before expanding the solver or designing an adapter; profile gift parity cannot be used as evidence for Yumior Depth Orbit parity.

Keep this isolated candidate off the Android default path until the target is resolved and a Java oracle verifies complete agreed pose/phase/settling behavior. No production wiring is present in `yumi-core/src/lib.rs` beyond exporting the module; it is not linked into the Android app.
