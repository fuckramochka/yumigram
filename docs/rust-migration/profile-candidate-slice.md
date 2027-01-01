# E09 — Profile candidate slice disposition

Status: **blocked; no implementation justified by current evidence**. This is a source-derived gate decision, not a claim that Profile V2 has a defect or a measured performance problem.

## Evidence reviewed

- E02 inventories Profile V2 capabilities and their owners. Profile routes, account state, permissions, balances, gifts, and media remain owned by the existing Java/Android and server-backed paths. E02 is a static inventory, not runtime acceptance.
- E04 identifies gift frame preparation, drawing, liquid/sparkle simulation, orbit math, and music animation as measurement targets. It explicitly records no physical-device trace, frame timing, allocation/GC profile, or established dominant cost.
- E08 finds no source-equivalent, measured candidate. `prepareGiftFrames()` reads and mutates `Gift` state while mixing layout, animation, interaction, and render-facing fields. Extracting a projection would require a complete input/output contract and Java oracle first.
- The C08 plan requires physical-device FrameTimeline and app/RenderThread evidence, repeated scenarios and variance, plus the receipt and exact artifact/configuration details. No such trace is present in the reviewed evidence.

## Decision

Do not add a Rust or Java helper slice under E09 yet. The mathematical helpers mentioned in E08 (`ProfileGiftOrbit` geometry and `ProfileGiftsView` projection formulas) are plausible isolation targets, but no evidence shows that any one of them contributes materially to end-to-end frame cost. A tiny copied formula such as ring selection or crowd scaling would be source-derived and testable, but would not address a measured bottleneck and would create a second implementation without a demonstrated benefit.

No application wiring, visible behavior, hit testing, controls, labels, permission decisions, or server-owned values are changed. Existing focused helper checks do not satisfy the missing device-trace gate.

## Re-entry criteria

Resume E09 after C08 supplies a physical-device capture and identifies a material cost in an exact profile path. Then trace that path's inputs and outputs, build a test-only Java oracle from the current implementation, and select only a bounded pure helper whose semantics can be compared exactly or with justified numeric tolerance. Keep it isolated with tests; leave app wiring to its separately gated integration work.
