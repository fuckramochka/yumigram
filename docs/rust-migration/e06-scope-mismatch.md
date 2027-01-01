# E05/E06 target-surface crosswalk

**Disposition: scope ambiguity recorded; no target selected.** This note compares repository wording and implementation references. It does not decide which surface E05/E06 should own.

| Evidence | Explicit target or behavior | What it establishes |
|---|---|---|
| Backlog E05 | “Pure orbit solver candidate”; `yumi-core/geometry.rs`; pose/phase/settling verified against Java | Names a generic orbit and the current geometry file, but does not name the Java class. |
| Current `geometry.rs` | Module comment says profile gift orbit; constants/index/projection match `ProfileGiftOrbit` | The current candidate is source-aligned to the profile gifts surface. It implements only stateless geometry, not the full solver. |
| Backlog E06 | “Optional geometry bridge”; “owner-reviewed Yumior compute adapter”; one batch, source-equivalent motion, no JNI per bubble, fallback | Names Yumior as the adapter surface and sets the batching/fallback contract; it does not name a specific Java owner class. |
| Masterplan Wave 3 | Lists both `YumiorOrbitPhysics` / `YumiorDepthOrbitView` and `ProfileGiftsView` / `ProfileGiftOrbit` as references; requires batch state in and immutable poses out where measured benefit exists | Treats the two implementations as references in the same wave, but does not assign E05/E06 individually to either one. |
| Yumior native acceptance | `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md` covers isolated Yumior settings components and manual screens A–H; it does not specify the ProfileGiftOrbit solver contract | Supplies Yumior UI acceptance, not a ProfileGiftOrbit differential oracle. |
| Profile gift Java source | `ProfileGiftOrbit` documents three tilted rings, formation, springs, touch/throw, collisions and per-satellite state | Defines a distinct physics/interaction surface from the Yumior settings component suite. |

## Observed distinction

`ProfileGiftOrbit` lives under `org.telegram.ui.Stars` and drives profile gifts. `YumiorOrbitPhysics`, `YumiorOrbitGesture`, `YumiorDepthOrbitView`, and `YumiDepthOrbitPanel/Session` are separate Yumior components. The repo names different source owners and behavior for each. A parity result for one does not establish parity for the other.

The present `yumi-core/src/geometry.rs` candidate matches constants and point projection from `ProfileGiftOrbit`; it does not yet implement pose/phase/settling or the richer Yumior physics surface. The E05 parity matrix is likewise scoped to `ProfileGiftOrbit`. Neither artifact establishes the E06 “Yumior compute adapter” contract.

## Clarification needed in the plan records

Before a differential oracle or bridge is treated as satisfying both tickets, the ticket records need to name the intended Java owner(s) and define whether E05 and E06:

1. target the ProfileGiftOrbit solver and a separate Yumior adapter, or
2. target Yumior physics only, or
3. cover both as separate sub-slices with separate source oracles and acceptance receipts.

No source implementation, adapter, test, or default behavior changed for this crosswalk. Relevant source/test paths: `TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftOrbit.java`, `TMessagesProj/src/main/java/org/telegram/ui/Components/yumior/YumiorOrbitPhysics.java`, `TMessagesProj/src/main/java/org/telegram/ui/Components/yumior/YumiorOrbitGesture.java`, `TMessagesProj/src/main/java/org/telegram/ui/Components/yumior/YumiorDepthOrbitView.java`, and `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md`.
