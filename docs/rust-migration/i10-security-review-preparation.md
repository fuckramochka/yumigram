# I10 — final security review preparation

**Status: PREPARATION ONLY / NO FINAL CLEARANCE.** This is a static evidence
crosswalk assembled from reports already in the repository. It is not the
independent I10 review, a candidate-bound audit, or a finding that the app is
secure. No runtime, device, APK, account, credential, signing material, or
release-secret inspection was performed for this crosswalk. I10 remains
**BLOCKED / NOT SATISFIED** until the review inputs below are available and an
independent reviewer records findings against one exact candidate.

## Review identity and boundaries

| Field | Current state |
|---|---|
| Candidate APK SHA-256 / package / version / signer fingerprint | `NOT AVAILABLE` — see `release-acceptance.md` |
| Source commit/tree and recursive submodule SHAs for final review | `NOT FROZEN` — existing security notes cite an earlier source snapshot and must be refreshed |
| Supported flavor/ABI matrix and packaged native inventory | `NOT VERIFIED` — B08 is static/partial; no candidate APK inspection |
| Independent reviewer and review date | `NOT ASSIGNED` / `NOT RECORDED` |
| Runtime, parity, crash/restart and device receipts | `NOT AVAILABLE` — J08 and J09 are not satisfied; I09 plan is explicitly `NOT RUN` |

The reviewer must pin the source tree and candidate artifact before accepting
evidence. Any source, submodule, dependency, build configuration, or APK change
after review invalidates the affected findings. Do not combine evidence across
candidate hashes. Use synthetic fixtures and opaque test IDs; never place
credentials, private account data, message/media contents, tokens or key
material in the review bundle.

## Static evidence crosswalk

| I10 area | Existing static evidence | What it supports | Required evidence still missing | Current disposition |
|---|---|---|---|---|
| Account/data access and ownership | `security.md` (I02) maps `UserConfig`, account storage and cleanup paths, existing local owner checks, and stale callback/slot-reuse threats. `DATA_CONTRACT.md` is a partial ownership inventory. | Threat model and design constraints: carry slot, stable owner ID and generation; reject stale results before effects; preserve one authoritative writer. | Refresh against frozen candidate; complete preference/file/plugin/wallet/native ownership inventory; synthetic multi-account switch/logout/relogin/process-death tests; actual effect-boundary generation checks; candidate-bound runtime receipts. | **PARTIAL STATIC CONTEXT**; no demonstrated race absence or data isolation pass. |
| JNI/FFI bounds, lifetimes and threading | `adr/ffi.md`, `adr/architecture.md`, and candidate boundary docs state fixed-width/versioned interfaces, pre-slice bounds checks, explicit ownership/status, no retained borrowed pointers, owner-generation validation, and no UI-thread blocking. | Review criteria for any approved bridge and known architecture constraints. | Enumerate every candidate-exported symbol and callsite; inspect compiled descriptors/headers and all `unsafe`; null/overflow/oversize/short-buffer/error tests; cancellation, thread attach/detach, destruction and stale-owner runtime tests; exact artifact/native inventory. | **POLICY/DESIGN ONLY**; no complete candidate bridge audit or Android proof. |
| Unsafe Rust/native code | Rust candidates and reports exist for isolated slices; `adr/ffi.md` calls for bounded input and unsafe review. | Identifies expected review topics and some isolated code boundaries. | Frozen source inventory of all Rust `unsafe`, C/C++ pointer arithmetic and JNI crossings; reviewer disposition per site; sanitizer/fuzz/property/negative test evidence where applicable; fatal-error and fallback behavior on candidate. | **NOT VERIFIED** as a complete candidate. |
| Secrets and signing | `supply-chain-review.md` (I03) records credential-like signing configuration in tracked Gradle config without reproducing values; it says key files and private values were not read. It requests owner-led history/use triage and CI access review. | A concrete unresolved concern and a safe route for authorized owner review. | Authorized private triage of tracked config/history and credential capability; repository/environment/Actions access policy and release-job permissions; signer fingerprint from actual APK; rotation/incident disposition if warranted. Never copy secret values into this report. | **OPEN OWNER TRIAGE**; no clearance. |
| Dependencies, licenses and provenance | I03 records lockfiles/toolchain pins and gitlinks, but no complete SBOM/license/provenance or vulnerability gate was evidenced. | Source locations and a preliminary metadata inventory. | Candidate-bound complete Cargo/Gradle/gitlink/prebuilt inventory; source hashes, licenses/NOTICE, vulnerability results and dispositions; provenance/attestation and reproducibility evidence; CI permission context. | **NOT VERIFIED**. |
| Privacy and diagnostics | `diagnostics-audit.md` (H09) statically reviews bounded enum diagnostics, opt-in defaults, crash summary boundaries, and possible raw exception/FileLog paths. | Specific data minimization controls and unresolved leak paths to investigate. | Fresh candidate path audit including `FileLog` serialization/export/retention, updater exceptions, NativeLoader stderr, plugin errors and tombstone UI/export; synthetic runtime tests for disabled/enabled/clear/export and redaction. | **STATIC PARTIAL**; actual log/export behavior and redaction unverified. |
| Permissions, components and external data paths | `parity-audit-design.md` and release gates identify manifest permissions, exported components, providers, intents/deep links, ABI/package contents and data channels as required checks. | A list of candidate surfaces to inspect. | Inspect compiled manifest and packaged outputs for each supported flavor; compare to frozen baseline; test exported entry points and grants; explain every permission/component delta with evidence. | **NOT VERIFIED**. |
| Native packaging / platform compatibility | `abi-16kb-audit.md` (B08) records source-level ABI/build evidence and missing APK/ELF/device checks. | Limits what can be inferred from Gradle filters and linker flags. | Candidate APK per supported flavor/ABI; inspect every `.so`, ELF metadata/build ID/dependencies/load alignment and ZIP alignment; runtime load/install smoke on required page-size environment. | **PARTIAL SOURCE AUDIT**; no package or runtime proof. |
| Push/reconnect/device behavior | `i09-push-reconnect-device-qa.md` gives a synthetic-account matrix and per-run receipt. It explicitly says no account or device was used. | A planned controlled test procedure and empty receipt format. | Provision authorized synthetic fixture; run locked 10/20/30/60-minute Wi-Fi/mobile/offline transitions on exact APK; retain sanitized timestamps/logs and failures; independently review. | **NOT RUN**; must not be treated as security or reliability evidence. |
| Parity, storage and process-death behavior | `domain-adapter-gate.md` (I07) marks adapter work blocked; `integrated-candidate-gate.md` (J08) says H08/G08/B09 unsatisfied; release acceptance requires candidate-bound G0–G9. | Establishes that candidate wiring, integrated parity and artifact gates are not proven. | I07 prerequisite evidence, exact APK reproducibility, H08 synthetic flows, G08 physical soak, storage/crash/restart and install/upgrade/rollback results, relevant differential tests and dispositions. | **BLOCKED**; no runtime/parity clearance possible. |

## Finding workflow for the independent reviewer

Use one issue per finding with a stable ID and record: affected source path and
line/symbol, candidate/source identity, security impact, preconditions,
reproduction or static reasoning, evidence link, severity, owner, remediation,
and retest result. Separate confirmed findings from hypotheses and missing
evidence. Mark a control `NOT VERIFIED` when a required test, artifact, or
source inventory is absent; lack of a report is not a clean result.

At minimum, independently review and disposition:

1. Cross-account access, logout/relogin slot reuse, stale asynchronous results,
   and exactly-once effects at the authoritative owner boundary.
2. All candidate Rust `unsafe`, native pointer/length arithmetic, FFI/JNI
   references and handles, integer conversions, allocation bounds, thread and
   callback lifetimes, cancellation, error mapping, and panic/abort behavior.
3. Tracked signing configuration and authorized CI/release-secret handling
   through the private owner workflow; report only metadata and disposition.
4. Full dependency, gitlink and prebuilt inventory, license obligations,
   vulnerability results, provenance and candidate reproducibility.
5. Permissions, exported components, providers, pending intents, file/URI
   grants, network/data channels and package differences against the baseline.
6. Diagnostics, crash reporting, exception paths, local retention, clear/export
   behavior and redaction under synthetic failures.
7. Candidate-bound runtime/parity evidence, including I09 and all applicable
   release gates; static design docs cannot substitute for execution receipts.

Do not run tests against a real user account. Do not inspect private signing
material or reveal secret values. If the owner needs credential history or
access-policy confirmation, the authorized owner performs that private check
and supplies a sanitized finding/disposition for the review.

## Clearance criteria

I10 cannot issue final clearance until all applicable findings have an explicit
disposition, the frozen source and exact artifact are identified, candidate
runtime and parity gates have receipts, and an independent reviewer signs a
dated report tied to the same APK SHA-256. Any unresolved critical/high-risk
finding, missing release secret triage, incomplete unsafe/FFI inventory,
unverified account isolation, or missing required runtime evidence keeps the
decision blocked. “No finding in the static notes” does not establish absence
of a vulnerability.

## Current decision

| Item | State |
|---|---|
| Static crosswalk prepared | `YES` |
| Fresh independent candidate audit | `NOT RUN` |
| Candidate-bound runtime/parity evidence | `NOT AVAILABLE` |
| Findings register and reviewer dispositions | `NOT CREATED` |
| I10 verdict | **BLOCKED / NOT SATISFIED — NO FINAL CLEARANCE** |

## Sources reviewed

- `docs/rust-migration/security.md` (I02 account/owner threat model)
- `docs/rust-migration/supply-chain-review.md` (I03 supply-chain/signing review)
- `docs/rust-migration/diagnostics-audit.md` (H09 diagnostics audit)
- `docs/rust-migration/adr/ffi.md` and `adr/architecture.md`
- `docs/rust-migration/abi-16kb-audit.md` (B08)
- `docs/rust-migration/domain-adapter-gate.md` (I07)
- `docs/rust-migration/integrated-candidate-gate.md` (J08)
- `docs/rust-migration/release-acceptance.md` and `RELEASE_GATES.md`
- `docs/rust-migration/i09-push-reconnect-device-qa.md` (I09 plan; not run)
- `docs/rust-migration/owner-handoff.md` (J10 handoff blockers)
