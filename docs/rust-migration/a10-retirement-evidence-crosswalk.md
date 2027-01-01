# A10 — retirement evidence crosswalk (E/F/G)

**Decision: NOT READY. No legacy code is retired or approved for removal.** This crosswalk checks the current A10 ADR against Masterplan §§5, 10, 11 and 15, and the E10/F10/G10 evidence. It does not authorize a production change.

## Masterplan retirement conditions

The masterplan requires a full feature matrix before deleting migrated code; two stable releases demonstrating no old-backend calls; a rollback release/path and compatibility proof; supported ABI/flavor evidence; caller inventory and exact deletion paths; regression proofs; an ADR and owner approval. `RUST_DEFAULT` still keeps fallback. `RETIRED` is a later state. The plugin ABI facade must not be removed. None of E/F/G currently establishes these conditions for a named, integrated slice.

## Crosswalk

| Area | Current evidence | Retirement evidence still missing | Status |
|---|---|---|---|
| **E — Profile/Yumior** | E02 static capability inventory; E03 replay-oracle plan; E04 source hot-path audit; E05 ring-geometry candidate only; E08 projection audit; E09 explicitly defers implementation; E10 crosswalk lists all visual areas NOT RUN. | Complete reachable-route parity; full ProfileGiftOrbit Java oracle and numeric goldens; differential candidate results; actual gesture/TalkBack/RTL/font/theme/reduced-motion device receipts; measured profile frame/allocation improvement; integrated supported-ABI artifact; two stable releases with no legacy calls; tested rollback. | NOT READY |
| **F — dialogs/list/search** | F01 contract; F02 synthetic fixture corpus (expected outcomes still need Java oracle); F03 static profiling audit; F07 isolated UTF-16 helper (3 tests); F08 isolated per-account LRU index (4 tests). F04 row projection is not implemented; F05 adapter is absent; F09 device QA is not run; F10 review says no integrated candidate. | Exact row identity/order/filter/topic/unread/click-target oracle; Java differential for text normalization/highlight and account generation/slot reuse; measured list/search hot path; F04/F05 implementation behind flag and fallback; F09 exact-APK device receipts and bounded-memory evidence; no-public-ABI removal review; two stable releases and rehearsed rollback. | NOT READY |
| **G — voice/round/media** | G01 source ownership audit; G02 synthetic WAV and PPM corpus (not a playable round-video fixture); G03 isolated Python model (5 tests); G04 isolated arithmetic (no Java differential); G05 stress matrix only; G06 source ownership audit; G07 adapter absent; G08 device soak NOT RUN; G09 compatibility matrix NOT RUN; G10 review explicitly defers retirement. D09 waveform math is isolated, with decoder-derived golden vectors absent. | App-ingestible synthetic fixtures; differential range/read and decoded-PCM goldens; approved adapter and full owner/fallback tests; actual Surface/callback/codec/audio focus/Bluetooth/background/call behavior; 30–60 minute physical-device soak, memory/stall/battery evidence, exact candidate APK; supported ABI/16KB proof; two stable releases and tested rollback. | NOT READY |

## Requirement-by-requirement audit

| A10 requirement | E/F/G evidence | Finding |
|---|---|---|
| Complete parity for a bounded slice | E10 NOT RUN; F04/F09 incomplete; G09 is a matrix with all cases NOT RUN. | Missing. Current inventory and test plans are not complete verified parity. |
| Differential correctness and applicable lifecycle/accessibility acceptance | E lacks full Java oracle and device replay; F has no shared Java/Rust list/text differential; G models/candidates are not app differential or device tests. | Missing. Rust-only unit tests prove only candidate-local examples. |
| Useful end-to-end performance and no unacceptable regressions | E04/F03 are source profiling plans; no profile/list trace; G memory profile is not measured and device soak absent. | Missing. No E/F/G candidate has a measured end-to-end benefit. |
| Supported ABI, APK identity and matching native symbols | No E/F/G integrated candidate APK; B04/B07/B08 are incomplete. | Missing. Candidate source tests do not establish packaged binary support. |
| Two stable releases without old-backend calls | No E/F/G candidate is integrated or in a stable release. | Missing. No release observations exist. |
| Tested rollback and data compatibility | E/F/G reports preserve legacy as authoritative, but no candidate install/disable/rollback receipt exists. | Missing. A stated fallback policy is not a tested rollback. |
| Exact callers/deletion diff, independent review, owner approval | F10/G10 defer; E10 is only a NOT RUN crosswalk. No deletion diff or owner approval. | Missing. No code removal proposal is actionable. |

## Decision and re-entry

Keep every current Java/native E/F/G owner and fallback. Do not infer retirement from isolated Rust/Python candidates, source audits, or future-oriented QA matrices. Reopen only for one explicitly named slice after it reaches `RUST_DEFAULT` with all applicable parity, device, performance, packaging and rollback receipts, then has two stable release records and an exact caller/deletion inventory reviewed by the owner. Until then, E10/F10/G10 remain NOT READY and A10 remains NOT READY.

## Sources checked

- `YUMIGRAM_RUST_MASTERPLAN.md` §§5, 10, 11, 15; `YUMIGRAM_RUST_BACKLOG.tsv` E01–E10, F01–F10, G01–G10, A10.
- `docs/rust-migration/adr/retirement.md`, `visual-acceptance-e10-crosswalk.md`, `f10-list-projection-retirement-review.md`, `media-retirement-review.md`.
- `e08-profile-projection-evidence-audit.md`, `profile-candidate-slice.md`, `player-kernel-integration-gate.md`, `list-search-device-qa.md`, `media-soak-gate.md`, `record-call-compatibility.md`.
