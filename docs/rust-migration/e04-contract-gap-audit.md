# E04 — render/allocation evidence gaps

**Disposition: incomplete; no measured optimization target.** E04 asks for an allocation/render audit that identifies actual cost while preserving the existing visual contract. The existing `orbit-profile-performance-audit.md` is a useful source map and capture recipe, but it explicitly has no physical-device trace, frame timing, allocation/GC profile, or proven dominant cost.

## Scope alignment

- `dialog-list-contract.md` is the F01 Telegram dialog-list inventory. It describes dialog identity, ordering, unread state, and row construction; it is not evidence for E04's Profile Orbit/View allocation and rendering question.
- E04's relevant surface is `ProfileGiftsView` frame preparation/drawing and `ProfileGiftOrbit` stepping, plus the profile list/header and music card paths listed in the E04 audit. Keep solver completeness (E05) and bridge design (E06) as separate gates.

## What is recorded

- Source locations and recurring work are mapped for gift frame preparation, Canvas drawing, liquid/sparkle updates, orbit math/collision, profile list/header, and music card animation.
- Existing source/static checks and synthetic helper benchmarks are called out with their limits; none measures end-to-end Android frame deadlines or RenderThread/GPU cost.
- A device capture recipe specifies a frozen APK, physical ARM64 device, scenarios, metrics, repeated runs, and AB/BA comparison including bridge overhead if a candidate is later proposed.

## Evidence still required to close E04

1. Attach the exact baseline APK digest and device/build/refresh-rate/thermal metadata.
2. Capture repeatable Profile V2 scenarios with Perfetto FrameTimeline and app-main/RenderThread/GPU tracks, separating gift counts and animation modes, profile scrolling/header behavior, and music playback/idle.
3. Include frame-time percentiles and deadline misses, CPU by target method, allocations/GC, PSS, and invalidation/wakeup rate, with raw trace paths and run variance.
4. Identify the measured dominant cost and its share of whole-frame cost. Until this exists, no helper or Rust slice is justified by E04.
5. If a candidate is selected, compare the same inputs and visual/gesture contract against Java, including snapshot/conversion/JNI overhead; this is follow-up evidence, not implied by the current source map.

**Current gate:** NOT MEASURED / NOT PASSED. No runtime or device result is claimed here. `ProfileGiftOrbit` ring projection currently present in `yumi-core/geometry.rs` is a small E05 geometry candidate; it does not close E04's measurement gate or implement the full solver.
