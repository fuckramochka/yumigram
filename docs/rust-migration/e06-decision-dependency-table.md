# E06 target and dependency table

**Scope status: unresolved.** This table maps both candidate targets to route, owner, oracle, device, and retirement dependencies. It does not select an E06 target.

| Dependency | Option A — ProfileGiftOrbit | Option B — Yumior Depth Orbit |
|---|---|---|
| **A02 route rows** | `PROFILE-02` is the direct profile gesture/tab/zoom/NFT-motion row; `PROFILE-01` supplies own/other profile capability context. `ROUTE-34` is account name/username/bio editing, not gift-orbit motion. No route-addition row currently names the `ProfileGiftsView`/gift-orbit motion contract. | `YUMIOR-01` covers Yumior routes/settings/favorites/shortcuts and `YUMIOR-02` themes/RTL/font scale/reduced motion. `ROUTE-38` covers Yumigram settings, not Depth Orbit physics. `PROFILE-02` mentions NFT motion but is assigned to Profile V2. No A02 row directly names the Depth Orbit controls, route, and physics contract as one slice. |
| **Android owners** | Simulation: `Stars/ProfileGiftOrbit`. Input, hit testing, draw order, reduced motion, visibility and account/lifecycle integration: `Stars/ProfileGiftsView`, called in `TelegramProfileGiftsView`. These responsibilities must be recorded separately when defining any adapter input/output. | Simulation: `Components/yumior/YumiorOrbitPhysics`. Gesture input: `YumiorOrbitGesture`. Drawing/accessibility: `YumiorDepthOrbitView`. Route/session lifecycle: `YumiDepthOrbitPanel` and `YumiDepthOrbitSession`. A source-level Java class list alone does not establish one end-to-end owner. |
| **E03 oracle** | `physics-replay-oracle.md` explicitly targets `ProfileGiftOrbit`; it specifies deterministic inputs and state snapshots but says there is no executed full Java oracle/golden trajectory. It is the directly aligned oracle plan for this option. | E03 is not a Yumior Depth Orbit oracle. The existing `OrbitPhysicsAudit`, `OrbitGestureAudit`, `OrbitSessionAudit`, `YumiorOrbitPhysicsCheck`, and depth-orbit scripts cover selected Yumior source/synthetic invariants, not a paired full-state replay with `ProfileGiftOrbit`. A distinct Yumior oracle and immutable replay fixtures would be needed. |
| **E05 candidate** | `yumi-core/src/geometry.rs` and `e05-solver-parity-matrix.md` are aligned to this surface. Current Rust scope is ring constants/index/projection only; complete pose, phase, settling, interaction, collision, and Java differential evidence remain absent. | Current `geometry.rs` is not a Yumior candidate. A Yumior-specific candidate/oracle boundary must be identified before E05 results can support this option. ProfileGiftOrbit ring math cannot be treated as Yumior motion proof. |
| **J06 device/interaction gate** | J06 calls for a separate ProfileGiftOrbit replay with numeric frame outputs, hit target, cancel/touch result, and matched running-app captures. No paired replay or device receipt exists. | J06 separately calls for Yumior Depth Orbit pose/phase/settle, target identity, cancel/pointer transfer, resize/visibility and reduced-motion evidence; source harnesses exist but no paired candidate/device receipt exists. |
| **J03 device/config gate** | Bind oracle/device receipts to an exact app/test APK, variant, API, ABI, locale, direction, theme, scale, orientation and motion setting. J03 is NOT RUN; its API 24 matrix cell conflicts with the test module's declared minSdk 26. | Same J03 build/device identity requirements. Include RTL, font scale, theme, orientation and reduced motion for the actual Yumior route. Component source tests do not prove locale transition, TalkBack utterances, or physical-device lifecycle; no J03 matrix cell is executed. |
| **Retirement gate** | A10 requires full `PROFILE-02` route parity, Java/Rust differential, actual gesture/accessibility/device proof, measured end-to-end benefit, supported ABI/package receipts, two stable releases without old calls, tested rollback, exact deletion/caller list, and owner approval. Current A10 is NOT READY. | A10 requires full Yumior route and component parity plus orbit-specific differential/device/accessibility evidence, measured end-to-end benefit, supported ABI/package receipts, two stable releases without old calls, tested rollback, exact deletion/caller list, and owner approval. Current A10 is NOT READY. |

## Cross-cutting observation

The backlog's E06 label says “Yumior compute adapter,” but the current E05 candidate and its oracle matrix target ProfileGiftOrbit. The A02 register has adjacent generic Profile and Yumior rows but no route row that resolves this ticket mapping. J06 and E10 deliberately keep ProfileGiftOrbit and Yumior Depth Orbit as separate evidence tracks. Therefore evidence should remain track-specific until the intended target is explicit in the ticket mapping; neither option can inherit the other's oracle, route, or acceptance receipts.

## Evidence still absent for both

- An explicit target-to-route mapping in A02, with each reachable gesture/control and callback represented.
- A named Java oracle owner and frozen replay fixture format for the selected surface.
- Paired Java/Rust results for full state/output, not just helper-local tests.
- Exact candidate APK identity plus J03/J06 Android and accessibility receipts.
- Measured end-to-end bridge benefit and an owner-reviewed fallback contract.
- A10 retirement evidence; no current source audit or plan is a retirement receipt.

No code, test, route CSV, or default behavior changed in this dependency map.
