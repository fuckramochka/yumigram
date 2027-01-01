# E08 — Profile pure projection audit

Status: source audit only; no measured hot path or approved Rust candidate yet. Sources are the current `optimization` checkout.

## Relevant surfaces

- `TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity2.java` owns profile UI, account/network callbacks, localization, RecyclerView/layout and display state. Most work in this class is Android-bound or reads mutable profile/controller state. Examples include `updateSubtitle` around lines 760–800 (user/chat/status and localized strings), header sizing around 1020–1090 (measured View geometry), and snapping/layout callbacks around 318–340. These are not Rust projection candidates as-is.
- `TMessagesProj/src/main/java/org/telegram/ui/Stars/ProfileGiftsView.java` owns gift orbit state and rendering. `prepareGiftFrames()` around line 1649 derives per-gift frame positions/depth/scale from mutable animation, layout, opening and interaction state; it is coupled to drawable/View state and is not a pure projection boundary yet. Nearby orbit formulas around 1813–1905 and coordinate/tangent calculations around 2410–2436 are the strongest mathematical candidates, but must be extracted only after the complete Java inputs, clamping, ordering, and output semantics are captured.
- Rendering methods (`Gift.draw`, `drawGiftLayer`, light arcs, shader setup) call Canvas/Drawable/Shader and depend on time, density, alpha, music and lifecycle. Keep them in Android. Do not port drawing or gesture delivery.

## Candidate boundary, conditional on measurement

Potential pure function: `projectGiftFrames(inputSnapshot) -> ordered Frame[]`, where input explicitly contains stable gift indices, orbit parameters, center, density-scaled constants already resolved by Java, opening/expand progress, drag/held state, and all values that affect branch decisions. Output would contain only numeric frame coordinates/depth/scale/visibility/order. No account lookup, drawable, View, Canvas, localization, storage, or callbacks may cross the boundary.

This remains a design hypothesis. The source currently mutates `Gift` objects and interleaves projection with frame preparation and render-facing state. A useful extraction must preserve array/list ordering, float precision/rounding, Java `Math` behavior, clamp boundaries, hidden/drop clipping, held gift behavior, and lifecycle invalidation exactly. The orbit equations in hit testing must stay consistent with projected frames.

## Required evidence before port

1. Complete a call/data-flow trace for `prepareGiftFrames`, its callers, all `Gift` fields read/written, and the formulas in the 1813–1905 / 2410–2436 regions.
2. Add a test-only Java oracle that accepts immutable synthetic snapshots and returns canonical numeric rows. Cover 0/1/many gifts, each opening mode, expand endpoints/intermediate values, tilt/roll, held/dragged gift, clipping/drop, invalid or extreme dimensions, and stable ordering.
3. Differential-test an isolated Rust projection against the oracle with tolerances derived from observed Java float behavior, plus exact comparisons for discrete ordering/visibility. Existing `YumiorOrbitPhysics` audits target a different orbit engine and do not prove `ProfileGiftsView` parity.
4. Measure actual device frame cost and allocation/GC contribution for gift preparation and the surrounding profile flow on the C01 protocol. Until a trace identifies material cost, keep the current Java path and do not claim a performance win.
5. If measurement supports extraction, batch one snapshot and one result per frame/generation. Never call JNI per gift. Existing legacy output remains the oracle/fallback until parity and visual/accessibility acceptance pass.

## Current result

No source-equivalent, measured candidate is established by this audit. The existing static checks under `Tools/profile-tests` and `Tools/standard-tests` cover selected ownership, lifecycle and orbit invariants, but are not a complete differential frame oracle and do not measure frame time. Physical-device traces and the Macrobenchmark module are currently absent per the associated C02/C04/E04 records.
