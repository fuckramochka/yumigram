# J10 handoff evidence matrix

**Status: NOT READY.** This matrix joins the current owner map and gate reports. It is a planning aid; no owner assignments, candidate identity, review decision, or release authorization are implied.

| Gate | Producer / reviewer role | Evidence that must be joined | Current state |
|---|---|---|---|
| J01 parity | Route inventory owner / independent completeness reviewer | Complete route register, per-route Java oracle, fixture identity, candidate result, disposition | Primary and additions tables have 44 + 23 rows; all `NOT VERIFIED`; additions need explicit parent/child links for repeated source paths. |
| J02 install pair | Artifact custodian + device operator / rollback reviewer | Baseline and candidate APK bytes, recomputed SHA/size, package/version/signer/ABI, pair ID, installed artifact, canaries, install and rollback receipts | No APK pair or device receipt. |
| J03 locale/device | Matrix coordinator and device operators / accessibility reviewer | Exact APK SHA, device/API/ABI/flavor, locale/theme/font/orientation, scenario result and raw evidence | Source mappings only; API 24/25 are below test `minSdk 26`; no device runs. |
| J04 baseline | Per-suite owners / independent result reviewer | Exact source/tree and toolchain, command, exit code, failure/skip record, environment | Inventory and command maps exist; Java/Gradle/device suite receipts are absent. |
| J05 Wave 1 | Integrator and benchmark operator / independent QA reviewer | One candidate SHA, D05 lifecycle differential, C06 paired A/B data, J04 baseline, build/smoke and preservation receipts | `NOT RUN / NOT SATISFIED`; candidate is not built, D05 and C06 evidence absent. |
| J06 motion/accessibility | Surface owner and gesture operator / TalkBack reviewer | Target-specific route, deterministic replay input and outputs, exact APK/device, RTL/rotation/reduced-motion/accessibility receipts | Static source maps only. E06 still has two distinct, unresolved target surfaces. |
| J07 recovery | Storage/migration owner and install operator / crash-recovery reviewer | Isolated namespace, deterministic kill point, DB/settings before/after, account identity, APK pair, recovery/rollback result | Plans and owner crosswalks only; no kill hooks or run receipt. |
| J08 integrated candidate | Build/artifact custodian and QA operator / ABI reviewer | Same candidate SHA across H08 Android preservation, G08 media soak, B09 reproducibility and native/ELF results | `BLOCKED / NOT SATISFIED`; no candidate APK bytes or integrated receipts. |
| J09 acceptance | J01–J08 owners / independent acceptance reviewer | Applicable G0–G9 evidence, exact candidate SHA on every receipt, blocker/exclusion disposition, review date | `NOT VERIFIED`; I09, E10, H10 and J08 proofs are not joined to one candidate identity. |
| C10 performance | Benchmark operator / independent performance reviewer | Frozen baseline/candidate and corpus, raw paired AB/BA samples, declared metric denominator/noise/threshold rules, C07–C09 and J09 references | `NOT SCORED`; no paired device measurements. Several statistical rules remain unfrozen. |
| I10 security | Security/data/FFI owners / independent security reviewer | Candidate and source identity, dependency/unsafe/JNI review, privacy-safe I09 receipts, owner signing disposition, findings and retests | `BLOCKED / NO FINAL CLEARANCE`; reviewer not assigned and candidate-bound runtime evidence absent. |
| Bundle and decision | Bundle assembler and artifact custodian / release owner | Immutable index, retained artifacts, sanitized receipts, changelog/limits, rollback packet, exact candidate SHA, dated owner decision | Bundle index and people assignments are unset; approval remains pending. |

## Identity rule

Artifact-dependent receipts must bind to the same immutable candidate APK SHA-256. Keep the artifact role (`baseline`, `reference`, `rebuild`, or `candidate`), artifact object ID, source/tree/submodule/toolchain identity, device/run ID, command, timestamp, result and raw-evidence hash explicit. Do not treat a reported historical digest as verified bytes or reuse a receipt after its APK changes.

## Handoff blockers

1. No exact reference/candidate APK bytes are available locally; raw CI #315 metadata and APK/checksum bytes are absent.
2. No accountable producer and independent reviewer are recorded for the required evidence rows.
3. J01/J02/J03/J04/J05/J06/J07 have no complete candidate-bound execution bundle; J08/J09 remain blocked.
4. C10 has no raw paired results, and I10 has no final independent clearance.
5. The local tree is dirty. Bind future receipts to source/tree and artifact identities, not commit SHA alone.

**Disposition: NOT READY.** Keep approval pending until owners attach and independently review the same-artifact evidence bundle. This matrix does not authorize rollout, publication, signing, deletion, or distribution.
