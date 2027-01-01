# E08 — current profile frame projection boundary

**Status:** source-only; no measured hotspot and no approved Rust boundary. This review checks `profile-projection-audit.md` and `e09-resume-criteria.md` against the current production route and Java implementation.

## Current route and owner

- The current construction site is `TMessagesProj/src/main/java/org/telegram/ui/ProfileActivity.java`: after `ProfileLayoutSelector.allowGiftOrbits(...)`, the active orbit path creates `ProfileGiftsView`, binds actions and music pulse, optionally gives it the Profile V2 split-layer parent, then adds it to `avatarContainer2` (around lines 7037–7058).
- If orbit mode is unavailable, that same branch creates `TelegramProfileGiftsView` instead. These are distinct runtime paths; a projection result cannot be inferred from the alternate native bubbles renderer.
- A source-wide search found no production `new ProfileActivity2` call site; `ProfileActivity2` has its own `of(...)` factory and constructors. The older audit's wording that assigns current profile ownership to `ProfileActivity2` should therefore be read as stale for this checkout. The calculation itself is in `Stars/ProfileGiftsView.java`, not either activity.

## What the candidate method actually does

`ProfileGiftsView.prepareGiftFrames()` is private and is called from both `drawBackLayer()` and `dispatchDraw()` when frame state is not prepared. These are render callbacks, not an existing pure projection API.

The method first clears `frameValid`, `frameDrawn`, and bounds on every mutable `Gift`. It can return early based on lifecycle/visibility, orbit support, and the current gift list. Otherwise it reads measured/scaled avatar geometry, view dimensions, density-derived constants, expansion/scroll/opening state, reduced-motion settings, visible music groove, and music energy. It samples uptime and advances persistent spin/orbit clocks.

Inside the gift loop it updates persistent presence, scatter, vanish, orbit, spring/drag, and velocity state; writes frame center/angle/radius and positions back to each `Gift`; derives depth/scale/order-related state; and later computes visibility/bounds used by hit-testing and drawing. Thus the plausible future numeric projection is a subset of a stateful frame-preparation pass. It cannot safely be described as a direct extraction of the entire method without first separating state advancement, ordering/clipping, hit-test state, and render-facing mutation.

## Boundary and remaining proof

The conditional `immutableSnapshot -> numeric frame rows` shape in E09 is consistent with the source only after a complete field read/write trace identifies which values are inputs, persistent animation state, and outputs. Inputs likely include resolved geometry/density, ordered stable gift identity, opening/expand/scroll state, reduced-motion state, groove/energy, drag/held state, and the relevant prior animation state. Exact fields and discrete ordering/visibility outputs remain to be frozen from the Java implementation.

The equations for projected frame positions also feed hit testing and gesture behavior. Any isolated output must preserve the same ordering, float behavior, clamps, clipping/drop handling, and frame-generation/lifecycle checks. Canvas, Drawable, shader, UI dispatch, account lookups, storage, and callbacks stay on the Java/Android side.

E09's C08 threshold is still unmet: the current reports have a capture recipe but no physical-device trace, raw samples, frame/CPU/allocation attribution, or measured material cost for this path. Static formula plausibility and unrelated `YumiorOrbitPhysics` checks do not establish a hotspot or parity. Keep the Java path authoritative until the route is measured and an immutable-snapshot Java oracle can produce source-pinned outputs for differential comparison.
