# H08 scenario ID crosswalk

**H08 status: NOT SATISFIED.** The identifiers below are receipt-row IDs to use if the integrated acceptance run is later prepared. They do not mean the listed checker ran or passed. Source preflight IDs are kept separate from H08 runtime scenario IDs.

## Scenario IDs to checker/source IDs

| H08 receipt ID | Flow and scope | Existing checker/source reference | Receipt result to bind |
|---|---|---|---|
| `H08-SET-01` | Current schema 11 export/import round-trip; compare each synthetic owner-scoped store before/after. | `H01` inventory; `YumiSettingsRegistry` / backup source; no full round-trip checker result recorded. | Per-store value hashes/diffs, import preview/apply outcome and candidate APK SHA. |
| `H08-SET-02` | Supported schema 1–10 and retired privacy key compatibility. | `H03` schema 1–11 source crosswalk; `check_h03` references in backup audit are parser-subset/stub scaffolding, not a full runtime checker receipt. | Input fixture hash, accepted/rejected keys, resulting active state, app restart/reopen outcome. |
| `H08-SET-03` | Malformed/unsupported schema and truncated payload rejection without changing state. | `H03`; parser source and existing backup checker scaffolding. | Before/after owner-scoped state, rejection reason and process exit/result. |
| `H08-SET-04` | Account/owner mismatch, interrupted multi-store apply, reopen and rollback/preservation. | `H03` and `J07` rollback plan; no process-death runtime hook/receipt recorded. | Synthetic account alias/slot, interruption point, each store's before/after hash and recovery result. |
| `H08-PLG-01` | Supported plugin ABI descriptors for candidate and approved baseline. | `H02` source signature crosswalk; `check_engine_contract.py` method-name check. | APK/DEX paths, descriptor dumps and comparison result under exact variant/ABI. |
| `H08-PLG-02` | Synthetic plugin load/unload, settings and native action round-trip. | H04 checker script `Tools/plugin-tests/check_h04_source_compat.py`; H05 script `Tools/plugin-tests/check_h05_synthetic_compat.py`; fixture `fixtures/h04_facade_probe.plugin` and H05 fixture. | Candidate runtime load/unload, setting/action values and counts, preserved state, crash result. Checker exits stay separate rows. |
| `H08-PLG-03` | Hook/overload/callback behavior, error paths and stale result rejection. | H04/H05 source checker IDs above; H04 checks selected parameter types/order and fixture shape, H05 checks source metadata/hooks/counts. | Exact invocation, argument/result hash, callback count/order, injected failure, stale-result outcome and log. |
| `H08-UPD-01` | Valid Java-owned patch reconstruction. | H06 updater oracle/source tests and H06 shared fixture requirements; no shared fixture execution receipt exists. | Base/patch/target fixture hashes, reconstructed byte count/hash, command/exit and same candidate SHA. |
| `H08-UPD-02` | Invalid base, malformed/truncated patch, cancellation/cleanup, URI/provider and policy rejection. | H06 source crosswalk; Java-owned Python/installer policies remain outside any Rust checker. | One row per rejection/cancel path with reason, staging cleanup, permission result and unchanged app/install state. |
| `H08-UPD-03` | Installer handoff and confirmation behavior. | H06 installer handoff source coverage; J02 install-over plan is a separate device gate. | Handoff result and intent/package metadata. If install success is claimed, bind a separate J02 device receipt to baseline/candidate pair. |
| `H08-UPD-04` | Rust delta presence/absence declaration. | H07 policy-boundary review and `delta-kernel-readiness.md`; current Rust updater delta is not implemented/integrated. | Explicit candidate contents scan and disposition. If absent, Java path owns the runtime result. If present, attach shared Java/Python/Rust vector differential. |

## J08/J09 artifact identity binding

Every `H08-*` row must include the same `candidate_sha256` that the J08 integrator uses for the H08 dependency. Copying the digest across rows is not enough: J09's common identity record must be backed by the retained APK bytes and recomputed SHA-256. Each row also records:

`scenario_id, candidate_sha256, package_id, version_code/name, flavor/build_type, ABI_set, signer_certificate_sha256, signing_schemes, device/API/build/ABI, fixture_hash, exact_command/test, exit_status, result, artifact/log_path, owner, reviewer, status`.

Use J09's artifact role `candidate` for all H08 rows; keep baseline/reference/rebuild roles separate. If any APK byte changes, the candidate SHA changes and every affected H08/J08 receipt must be recollected. H08 does not satisfy J08 G08 media soak or B09 reproducibility rows.

## Current limitations

- `check_engine_contract.py`, H04 and H05 source checks do not prove DEX descriptors, Chaquopy/JVM dispatch, plugin behavior or candidate runtime.
- The H03 parser-subset and stub-parser lifecycle scaffolding are distinct, unrun evidence and do not prove full multi-store restore/crash safety.
- H06 source tests and proposed protocol vectors do not prove a candidate-bound APK reconstruction or installer result.
- No APK/DEX identity or device receipt is available here. All `H08-*` scenarios therefore remain **NOT RUN** and H08 remains **NOT SATISFIED**.
