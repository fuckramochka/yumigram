# E06 scope options

**Status: comparison only. No option selected.** E06 is currently `NOT_STARTED`. This note separates the two source surfaces named by the plan records and lists the acceptance work each would need.

| Option | Candidate Java surface and owners | Existing Rust evidence | Acceptance prerequisites |
|---|---|---|---|
| **A. Profile gift orbit** | `org.telegram.ui.Stars.ProfileGiftOrbit`, called within `ProfileGiftsView` and `TelegramProfileGiftsView`. This model owns satellite formation, time stepping, held/launch state, springs, collision response, and per-gift geometry. | `yumi-core/src/geometry.rs` copies the three ring constants, ring-index mapping, and stateless ring point math. The E05 parity matrix is scoped to this Java class. No full state solver or Java differential oracle exists. | Freeze an input/event/state schema for `ProfileGiftOrbit`; add a test-only Java replay oracle and deterministic traces; verify pose, phase, settling, identity changes, reduced motion, and collision states against Rust; show measured benefit and bounded one-batch ABI; retain Java fallback and profile visual/gesture behavior. Profile parity alone does not satisfy Yumior settings component acceptance. |
| **B. Yumior Depth Orbit** | `YumiorOrbitPhysics`, `YumiorOrbitGesture`, `YumiorDepthOrbitView`, and `YumiDepthOrbitPanel` / `YumiDepthOrbitSession`. Physics, gesture dispatch, view rendering, and session/panel orchestration have separate owners. | The `geometry.rs` candidate does not implement this surface. The masterplan names these classes as Wave 3 references and requires deterministic gesture/motion replay, but no E05/E06 Rust implementation or batch bridge is wired. | Freeze the exact checked-out constants/formulas, sample order, and `dt` policy; create Java golden replay for frames, gestures, cancel, resize, reduced motion, RTL and interrupted lifecycle; compare full poses and click/setting state; obtain Yumior native suite and device visual/TalkBack receipts; measure an end-to-end one-batch boundary; keep touch, drawing, accessibility and session ownership in Android with a validated fallback. |

## Plan text that leaves the target open

- Backlog E05 says “Pure orbit solver candidate” and points to `yumi-core/geometry.rs`; it does not name a Java class.
- Backlog E06 says “owner-reviewed Yumior compute adapter”, with one batch, source-equivalent motion, no JNI call per bubble, and fallback; it does not name a Java owner class or explicitly require that E05 and E06 use the same solver.
- Masterplan Wave 3 names both the Yumior Depth Orbit family and Profile V2 gift views as references. Its replay and immutable-pose requirements describe a suitable boundary but do not assign tickets to the two surfaces.
- `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md` covers isolated Yumior component and settings screens. It explicitly says component tests do not prove signed-in navigation, TalkBack utterances, GPU rendering, every keyboard/device case, or long-term performance. It is not a `ProfileGiftOrbit` physics oracle.

## Shared constraints for either option

E06 requires owner review, a measured reason to bridge, one bounded batch, no per-item JNI calls, source-equivalent motion, and a safe fallback. Android view, gesture, rendering, accessibility, account/session, and lifecycle ownership must stay with their current owners unless a separate ticket changes those boundaries. The default path cannot switch on the basis of source similarity or isolated helper tests.

This note records evidence and prerequisites only. It does not change E05/E06 status, choose a target, or modify code, tests, and user-facing behavior.
