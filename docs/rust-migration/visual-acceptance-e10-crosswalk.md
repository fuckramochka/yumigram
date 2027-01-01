# E10 — Final visual acceptance crosswalk

**Status: NOT RUN / not accepted.** This crosswalk combines E07/E08/J06 planning evidence with the current Yumior acceptance contract. It does not treat source audits or host scripts as Android visual acceptance.

| Acceptance area | Required evidence | Current evidence | Status |
|---|---|---|---|
| Gift-orbit visual and hit-test parity | Java `ProfileGiftOrbit` oracle + deterministic replay for 0/1/many gifts, opening/expand, drag/held, clipping/drop, resize; numeric outputs and target identity | E03 documents replay scenarios but explicitly lacks full Java source oracle/golden values. E05 Rust code is ring geometry only and has no differential harness. | NOT RUN |
| Yumior Depth Orbit motion | Same replay input/time series; poses, phase, settle duration, hit target, cancel/pointer transfer, interruptions | Existing Yumior audits/scripts cover selected synthetic invariants; they target a different orbit from ProfileGiftOrbit. No paired baseline/candidate receipt. | NOT RUN |
| Gesture ownership | Physical touch and pointer-transfer/cancel tests, parent interception restored, no stale click/selection | J06 lists source-level script coverage and physical scenarios. No device run. | NOT RUN |
| Profile V2 routes and cards | Self/other profile, hidden/permission states, gifts/music/wallet/media, back/rotation; no route or state change | E02 is a static capability inventory. Comprehensive signed-in route/accessibility receipt absent. | NOT RUN |
| Reduced motion and lifecycle | Toggle on/off; attach/detach/hidden/replaced model; no continuous work while disabled, clean listener shutdown | Source checks exist for selected wiring; no actual-device lifecycle receipt or comparative replay. | NOT RUN |
| Themes/locales/layout | Light/dark/custom, Ukrainian/English/Russian/German, RTL, narrow viewport, large font and orientation; no clipping/layout shift | `YUMIOR_DESIGN.md` and `YUMIOR_ACCEPTANCE.md` define requirements. J06 supplies a matrix, but no complete run receipts. | NOT RUN |
| TalkBack/accessibility | Actual roles, labels, checked/disabled state, focus order, actions and announcements across relevant routes | Existing acceptance document says its instrumentation does not prove TalkBack utterances. No screen-reader receipt found. | NOT RUN |
| Render/performance acceptance | Same-device release-like baseline/candidate, exact APK SHA, replay plus frame/allocation metrics under C01 | E04 is a source audit; C02 setup is partial and C04 device trace is absent. No measured candidate or matching APK evidence. | NOT RUN |
| Yumior native component suite | Isolated offline test target, explicit target-ID guard, 18 native test methods/14 classes, actual Android measurement and accessibility state | Acceptance doc provides command and expected count; no execution receipt in current evidence. | NOT RUN |
| Hub, detail pages and scrolling | Run captures A/B: opaque toolbar/no overlap, exact spacing, top/bottom reserves, native scrollbar, stable rows as real async state changes; open all six detail pages | Criteria are specified in acceptance doc, but the E08/J06 reports do not include per-page device receipts. | NOT RUN |
| Appearance controls and forms | Capture C/G: full-row hit target, checked/disabled semantics, preview cancel/apply, one modal, keyboard-visible reachability, canceled form does not save | Static capability/motion matrices do not show actual touch, keyboard or state receipts. | NOT RUN |
| Search and lyrics player | Capture F/H: live-row highlight, toolbar continuity, no stale hidden filter, saved filters; two lyric changes, spring continuity and reduced-motion behavior | No paired running-app capture or playback receipt is present. | NOT RUN |
| Exact visual/design rules | Review all 20 `YUMIOR_DESIGN.md` rules, including no extra copy/ornament, real states, stable async layout, reusable components, localized plain labels and honest metrics | Crosswalk covered themes/layout generally but had no rule-by-rule results. No visual reviewer receipt found. | NOT RUN |

## Gate decision

E10 cannot pass from current evidence. No comparative visual golden is available for `ProfileGiftOrbit`, no candidate is integrated, and no Android device/instrumentation receipt exists. A passing host audit, a Rust unit test, or a reference board is insufficient. Keep existing Java/View rendering and interaction as the reference. Do not claim “zero visual change” or enable a geometry backend by default.

The crosswalk is intentionally broader after direct comparison with the acceptance source: its original rows did not explicitly break out the Yumior isolated native suite, all six detail pages, keyboard/forms, search/player scenarios, or the twenty design rules. Those areas are now listed above and remain NOT RUN; a general theme/layout pass cannot stand in for them.

## Minimum receipt to reopen

For a named slice, attach exact source HEAD and APK SHA/package/certificate, device/API/density/refresh rate, flavor, locale/direction, theme, font scale, reduced-motion state, synthetic input fixture/version, baseline and candidate numeric replay, screenshots/recording of the running app where visual comparison needs it, TalkBack/action results, and per-case pass/fail/not-run. Include differential tolerance rationale and measured frame/allocation results. Cover profile gift orbit separately from Yumior Depth Orbit. Missing scenarios stay NOT RUN; aggregate acceptance remains NOT RUN until every applicable row passes on approved Android hardware.

## Sources crosswalked

- `YUMIGRAM_RUST_MASTERPLAN.md` §§2, 6, E workstream and gates G2/G5.
- `YUMIOR_DESIGN.md`; `TMessagesProj_AppTests/YUMIOR_ACCEPTANCE.md`.
- `docs/rust-migration/physics-replay-oracle.md` (E03), `profile-projection-audit.md` (E08), `motion-accessibility-qa-matrix.md` (J06), `orbit-profile-performance-audit.md` (E04), and `profile-v2-capabilities.md` (E02).
