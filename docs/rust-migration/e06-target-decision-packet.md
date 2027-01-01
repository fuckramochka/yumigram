# E06 target decision packet

**Decision state: unresolved. No target selected; E06 remains `NOT_STARTED`.** This packet consolidates the backlog wording, the existing `yumi-core` candidate and the two owner maps. It does not authorize an implementation or a default switch.

## Why a decision is needed

E05 is described as a “Pure orbit solver candidate” and points to `yumi-core/geometry.rs`, without naming a Java owner. The current geometry helper mirrors only ring constants, ring selection and stateless point projection from `ProfileGiftOrbit`.

E06 is described as an “owner-reviewed Yumior compute adapter”, requiring a bounded batch, source-equivalent motion, no JNI call per bubble and fallback. It does not name the Java owner class or say whether E05 and E06 share one solver.

The masterplan names both Profile V2 gift orbit and Yumior Depth Orbit surfaces. Their state, gesture, view and session owners differ. A parity result for either surface cannot close the other surface's gates.

## Target options

| Option | Java owners | Existing Rust fit | Evidence needed before implementation can be called parity work |
|---|---|---|---|
| **Profile gift orbit** | `Stars/ProfileGiftOrbit.java`; wrappers and input/view ownership in `ProfileGiftsView.java` and `TelegramProfileGiftsView.java` | `geometry.rs` is a narrow projection subset. The E05 matrix currently targets this surface. | Freeze a source-pinned Java replay and complete per-frame state schema; compare phase, settling, identity changes, reduced motion, gesture and collision behavior; then measure a bounded batch including bridge cost and retain a validated Java fallback. Profile receipts do not satisfy Yumior UI acceptance. |
| **Yumior Depth Orbit** | `Components/yumior/YumiorOrbitPhysics.java`, `YumiorOrbitGesture.java`, `YumiorDepthOrbitView.java`, `YumiDepthOrbitPanel.java` and `YumiDepthOrbitSession.java` | Current `geometry.rs` is not a mirror of this surface. | Freeze Yumior-specific physics and gesture replay, including `dt`, resize, cancel, reduced motion, RTL and interrupted lifecycle; compare full poses and user-visible state; collect Yumior route, visual, accessibility and device evidence; measure one batch across the bridge. |
| **Separate sub-slices** | Each set above keeps its existing Java owner | Requires separate Rust APIs/candidates or a precise shared primitive contract | Maintain separate oracle fixtures, hashes, receipts and retirement gates for each surface. Shared ring math alone cannot stand in for either full-solver proof. |

## Required owner decision

Before E05/E06 oracle work is treated as one plan, the ticket owners need to state:

1. Which Java owner class is the E05 oracle and which Java owner class is the E06 adapter target.
2. Whether E05 and E06 describe one surface, two separate slices, or a shared primitive plus separate adapters.
3. The candidate Rust API and batch boundary for each selected surface, including input/output fields and fallback owner.
4. Which source test/replay and device acceptance receipt belongs to each target; keep ProfileGiftOrbit and Yumior evidence separate.
5. Who owns each Java oracle, Rust candidate, Android bridge, device receipt and independent parity review.

## Current gate status

- E05: `PARTIAL / NOT VERIFIED`; `geometry.rs` is only stateless ring math and no full Java/Rust differential is recorded.
- E06: `NOT_STARTED`; no approved target, adapter, bridge, measured benefit or fallback proof exists.
- E03/E04 and E07/J03/J06/E10 evidence is surface-specific and not interchangeable.
- No implementation, source changes, tests, build, device run, or target decision was made for this packet.
