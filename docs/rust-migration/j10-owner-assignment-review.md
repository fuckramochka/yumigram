# J10 owner assignment review

**Status: NOT READY.** This review maps the J10 proof-bundle checklist to the roles required by backlog J01–J09. It names role types only; it does not infer people from document authorship or approve any action.

## Evidence owner map

| Evidence | Accountable role needed | Required handoff fields | Current gap |
|---|---|---|---|
| J01 parity register | Route inventory owner; independent completeness reviewer | Route/source, expected behavior, fixture/oracle, candidate backend, status, evidence link, owner, reviewer | Main + additions CSV exist, but all rows are `NOT VERIFIED`; completeness and artifact-bound receipts remain open. |
| J02 install-over | Baseline artifact custodian; synthetic-device operator; rollback reviewer | Baseline/candidate APK SHA, package/signer/version, device/API, canary values before/after, command/result, rollback result | No verified APK pair/device receipt. |
| J03 device/locale | Device-matrix coordinator; per-device operator; accessibility reviewer | Device/build/API, flavor, locale/theme/font/orientation, exact APK SHA, scenario, result and raw receipt | Source test mappings exist; supported matrix has not been run. |
| J04 regression | Suite owner for each host/JVM/instrumentation suite; independent result reviewer | Exact source/tree and toolchain, command, exit status, known failures, environment, artifact identity where applicable | Inventory/crosswalks exist; no consolidated executed suite receipt. |
| J05 Wave 1 | Integration owner; benchmark operator; independent QA reviewer | Candidate SHA, build and smoke receipts, D05 lifecycle, C06 AB/BA data, J04 results, UI/data preservation | Gate remains `NOT RUN`; dependencies and candidate are unverified. |
| J06 motion/accessibility | Surface owner; gesture QA operator; TalkBack/reduced-motion reviewer | Surface and route, device/configuration, exact candidate, replay inputs, geometry output, accessibility result | Static mappings only; no candidate-bound replay or device receipt. E05/E06 target scope still needs owner resolution. |
| J07 crash/rollback | Storage/migration owner; crash-recovery reviewer; install operator | Isolated namespace, kill point, DB/schema before/after, account slot, APK pair, recovery and rollback output | QA/source crosswalks identify owners and missing kill hooks; no execution receipt. |
| J08 integrated candidate | Artifact custodian/build owner; integration QA lead; ABI/native reviewer | Immutable APK, SHA/size/package/signer, source/tree/submodules/locks/toolchain, ABI/ELF, H08/G08/B09 receipts | No common candidate APK identity or linked integrated receipts. |
| J09 release acceptance | Independent acceptance reviewer; J01–J08 evidence owners | G0–G9 applicability, exact APK SHA per receipt, blockers/exclusions, dispositions, reviewer/date | NOT VERIFIED; required J08/I09/E10/H10 evidence is not joined to one candidate. |
| C10 scoreboard | Benchmark owner; independent performance reviewer | Frozen baseline/candidate, workload/device, AB/BA samples, raw data, variance/noise, thresholds, disposition | No paired device results; scoreboard not scored. |
| I10 review | Independent security reviewer; security/data/FFI owners for findings | Candidate/source identity, threat scope, unsafe/FFI findings, dependencies/provenance, privacy, disposition and reviewer/date | Preparation/crosswalk only; no final clearance. |
| Bundle and owner decision | Bundle assembler; artifact custodian; release owner | Immutable index, sanitized evidence links, changelog/limitations, rollback plan, exact candidate SHA, permitted scope, decision/date | Bundle fields and named people remain unset; approval stays pending. |

## Minimum fields for each assignment

Every role assignment should record the person/team, scope, deliverable, evidence location, due/status, and whether that person is the evidence producer or independent reviewer. Each receipt should include the exact source commit/tree and candidate APK SHA where artifact-dependent, command/procedure, environment, timestamp, exit/verdict, raw result reference, failures/skips, and disposition owner. A single person can own production and operation only when the separate independent review role is still recorded.

Artifact custody must be separate from a reported digest: retain the exact tested APK or an immutable content-addressed reference and provenance. The bundle must not contain signing keys, credentials, real account data, or private media. Rebuild or APK changes require a new candidate identity and rerun of affected checks.

## Current disposition

The role labels above are assignments still to make, not named owners. J01–J09 plus C10 and I10 do not yet supply a complete candidate-bound proof set. J10 remains **NOT READY** until the named roles attach their receipts and an owner reviews the immutable bundle. This review makes no release, build, push, signing, publication, distribution, or rollout decision.
