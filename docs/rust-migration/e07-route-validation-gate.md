# E07 — route-specific orbit validation gate

**Disposition: NOT PASSED / NOT RUN.** Keep ProfileGiftOrbit and Yumior Depth Orbit as separate validation tracks. A passing result on one route does not count for the other.

## Route A — ProfileGiftOrbit

| Gate | Owner and evidence | Current state |
|---|---|---|
| Target and route | `ProfileGiftOrbit` simulation; `ProfileGiftsView` owns touch, hit test, draw ordering, reduced motion and account/lifecycle integration; `TelegramProfileGiftsView` is the caller. Bind this to its own `PROFILE-02` route and an explicit gift-orbit motion subroute. | A02 has profile capability rows, but no dedicated gift-orbit motion row. E06 target mapping is unresolved. |
| Numeric oracle | Freeze identical ordered IDs, environment, seeded private state and event stream; compare all per-satellite and aggregate state after every event/frame. Include formation, dt, spin, grab/drag/release/cancel, reduced motion, add/remove/reorder, collision, pulse, pop and draw order. | E03/E05 define the record and output matrix. Rust currently covers only ring constants/index/stateless projection. No full Java oracle, golden trajectory, candidate solver, or differential receipt. |
| Route interaction | On the actual route, capture hit identity, touch result, drag/cancel/release behavior, visibility and lifecycle against the same replay input. Keep numeric state comparison separate from visual screenshots and accessibility observations. | No candidate route integration or matched device receipt. |

## Route B — Yumior Depth Orbit

| Gate | Owner and evidence | Current state |
|---|---|---|
| Target and route | `YumiorOrbitPhysics` simulation, `YumiorOrbitGesture` input, `YumiorDepthOrbitView` drawing/accessibility, and `YumiDepthOrbitPanel` / `YumiDepthOrbitSession` route/session lifecycle. Add an A02 row naming the reachable route, controls and physics contract. | This is separate from `PROFILE-02`; current route additions do not bind one row to the whole orbit motion contract. No Yumior full-state Java oracle is recorded. |
| Numeric oracle | Freeze Yumior-specific inputs and ordered events; compare pose, phase, settling, target identity, pointer transfer/cancel, resize/visibility and reduced-motion behavior per frame. Use Yumior-owned constants and Java reference outputs. | `geometry.rs` and E05/ProfileGiftOrbit vectors are not a Yumior candidate or oracle. Existing Yumior source checks are selected invariants, not paired full-state replay. |
| Running-app and accessibility | Run the exact Yumior route on the identified APK/device; capture named frames and separately record touch outcomes, focus/utterances, locale/direction, theme, font scale and reduced-motion state. | E10 lists no orbit method among 18 source-declared native test methods. No Android replay, capture, TalkBack or device receipt exists. |

## Shared closure conditions

1. Record the selected route ID, Java owner, Rust candidate, test APK and app APK SHA-256. Do not merge the two route identities in one receipt.
2. Freeze route-specific Java oracle inputs and outputs first. Then run same-input Java/Rust differential with canonical input/output hashes, command, exit code and explicit tolerance.
3. Bind J03 configuration to the exact run: variant, API, ABI, locale/direction, orientation, theme, font scale and reduced-motion setting. J03 remains unrun; the API 24/25 cells are unsupported by the current test APK `minSdk 26`.
4. Bind J06 results to the same candidate APK and route. Keep numeric replay, running-app visuals, gesture outcome, TalkBack and performance as separate evidence.
5. Keep E10 source-test presence distinct from execution. Its 18 methods across 14 classes do not include a ProfileGiftOrbit or Yumior Depth Orbit method, and source declarations are not run receipts.
6. Only after parity and route receipts exist can measurement or retirement gates be considered. E06's intended target remains unresolved; no target choice is inferred here.

## Status summary

| Track | Java oracle | Full Rust solver | App wiring | J03/J06 receipts | Verdict |
|---|---|---|---|---|---|
| ProfileGiftOrbit | Planned, not executed | Ring projection subset only | None evidenced | None | NOT PASSED |
| Yumior Depth Orbit | No full replay oracle evidenced | No matching candidate evidenced | No candidate integration evidenced | None | NOT PASSED |

