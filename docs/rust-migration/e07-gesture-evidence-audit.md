# E07 — gesture evidence audit

Status: **NOT PASSED**. Existing plans and host harnesses describe useful checks, but this audit found no E07 independent Android test receipt, candidate-versus-Java replay, or physical-device visual receipt. No tests were run for this audit.

## Requirement and source of truth

Backlog E07 depends on E06 and J06. It requires independent Android tests showing touch, cancel, rotate, RTL, Profile NFT gestures, and actual visual replay unchanged. `YUMIGRAM_RUST_MASTERPLAN.md` requires real Android gesture and screen acceptance before default use (W3); source checks alone do not establish parity.

There are two separate gesture owners and their evidence must not be substituted:

- Yumior Depth Orbit: `YumiorDepthOrbitView.Stage` and its Java gesture/physics helpers. `native-gesture-acceptance.md` maps the existing `check_yumior_depth_stage.py` and host audits to this path only.
- Profile gifts/NFT: `ProfileGiftsView` and `ProfileGiftOrbit`. `physics-replay-oracle.md` is the relevant Java oracle; existing profile gesture lifecycle/velocity checks are synthetic extraction/source harnesses, not Android dispatch receipts.

`motion-accessibility-qa-matrix.md` and `motion-accessibility-qa.md` are test designs. The latter records the earlier empty ADB inventory and says J06 still depends on E03/E06/J03 evidence. Existing `YUMIOR_ACCEPTANCE.md` supplies visual, RTL, font-scale and accessibility expectations.

## Evidence still needed

- Complete E06 bridge/candidate review and exact Java golden replay for both gesture owners, including hit identity, thresholds/retraction, pointer changes, UP/CANCEL, invalidation, rotation/resize and deterministic frame gaps.
- Independent Android instrumentation tests that dispatch real touch events to both owners and compare per-event state, callback count, interception and final selection against Java. Cover LTR/RTL, rotation, Profile NFT, narrow/large-font configurations and reduced motion.
- Device receipts with source/candidate revisions, API/device, locale/layout direction, density/font scale, exact commands and exit codes, input coordinates/frame sequence, expected/actual state, and screenshots or replay artifacts against approved visual references.
- Manual TalkBack focus/action/utterance and reduced-motion interaction receipts; automated component tests do not prove spoken output.

## Gate

Keep E07 **NOT PASSED** until E06 supplies an owner-reviewed candidate and Java oracle, the independent Android suite passes for both owners, and device visual/RTL/rotation/profile-NFT receipts plus manual accessibility results are attached. Any changed target, callback, cancellation, selection, interception, visual replay or announcement fails parity. No default switch or legacy retirement follows from the current source-level evidence.
