# A10 — owner review checklist

**Use:** attach one copy to a named feature-slice retirement proposal. Checklist completion is not itself approval. Keep status `NOT READY` until evidence is attached; do not remove source during this review.

## Required reviewers and decisions

| Role | Required review | Record |
|---|---|---|
| Slice owner | Confirms scope, user-visible contract, legacy call path, feature flag and fallback behavior; decides whether removal is needed. | Name, date, decision, unresolved behavior |
| Independent parity reviewer | Checks complete route/action inventory, Java/native oracle, fixtures, differential results, error/boundary and lifecycle/account-owner cases. Must not be the sole author of the candidate. | Name, evidence links, findings/disposition |
| Android/API compatibility reviewer | Checks Java/plugin public ABI, package/update identity, permissions/components, accessibility and supported flavor behavior. | Name, commands/artifacts, findings |
| Native/build reviewer | Checks ABI matrix, 16KB alignment, symbols/build IDs, unsafe/bounds/lifetime, dependency/runtime duplication and reproducible build. | Name, tool versions, exact artifact SHA, findings |
| QA/device reviewer | Checks same-device baseline/candidate, visual/touch/accessibility, install-over/rollback, soak and regression receipts applicable to slice. | Name, device/configuration, receipts, verdict |
| Security/privacy reviewer | Reviews account isolation, diagnostics, dependency provenance/licenses and any data/schema implications. No secret values in report. | Name, scope, findings/disposition |
| Release owner | Separately approves or rejects exact removal diff and rollback/release plan after two stable-release receipts. | Name, date, exact APK SHA(s), explicit decision |

One person may fill more than one role only when the release owner records the reason; the independent parity review must remain independent of candidate authorship. Any unresolved critical/high finding blocks the proposal.

## Exact diff inventory (one row per changed/deleted path or symbol)

| Field | Required value |
|---|---|
| Slice / parity IDs | Bounded feature name and every affected `FEATURE_PARITY.csv` ID |
| Repository identity | Source commit + tree, branch, recursive submodule SHAs |
| Path and symbol | Exact repository path, class/function/exported symbol, line or symbol range at reviewed base |
| Change | Delete/replace/redirect; exact old and new implementation paths; attach immutable diff hash |
| Callers | Enumerated direct and reflective/JNI/plugin callers, call sites, owner and evidence command/search result |
| Public compatibility | Java/Kotlin/plugin/JNI/C ABI visibility, descriptor/symbol impact, package/resource/manifest impact; explicitly state none only with evidence |
| Runtime ownership | Lifecycle, thread, account/session generation, storage/network/UI effect owner before and after |
| Fallback | Flag default, recoverable errors, load/unsupported ABI behavior, fatal-crash limitation, rollback route and tested receipt |
| Data contract | Database/preferences/schema/serialization effects; migration and downgrade/readability proof; say “no data change” only with evidence |
| Replacement proof | Oracle/fixture versions, differential/property/fuzz tests, exact commands and exit codes, device and performance receipts |
| Release evidence | Two stable release IDs/dates and APK SHA-256 values; telemetry/diagnostic evidence that legacy path was unused without payload capture |
| Risk and disposition | Known limitations, reviewer findings, severity, owner for each unresolved item, accepted/rejected rationale |

## Decision record

```text
Feature slice and parity IDs:
Reviewed base commit/tree:
Exact diff hash and inventory location:
Two stable releases + exact APK SHA-256 values:
Applicable G0–G9 receipts:
Rollback/install-over receipt:
Reviewer names and findings:
Unresolved blockers:
Decision: NOT READY | REJECT | APPROVE REMOVAL
Release owner / date / exact reviewed diff hash:
```

`APPROVE REMOVAL` is valid only when every applicable receipt is present, the old backend was unused in two stable releases, rollback is tested, no public ABI or supported behavior is lost, and the owner explicitly approves this exact diff. Approval never authorizes deleting the plugin ABI facade or unrelated shared engine code. Current project status remains **NOT READY** (see `adr/retirement.md`).
