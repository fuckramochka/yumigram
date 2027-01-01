# I10 — independent reviewer receipt checklist

Use one checklist per frozen candidate. Record source commit/tree, recursive submodule SHAs and APK SHA-256 in every receipt. Current entries are **NOT RUN**; attach evidence and reviewer finding IDs when available. Keep secrets and account data out of this file.

| # | Receipt to collect | Minimum contents | Status |
|---|---|---|---|
| 01 | Candidate identity | APK bytes/hash, package/version/flavor, signer fingerprint, ABI/native inventory, source/tree/submodule identity, build provenance | NOT RUN |
| 02 | Account ownership | Synthetic account switch, logout/relogin slot reuse, late callback, process death; owner check immediately before each effect | NOT RUN |
| 03 | FFI/JNI inventory | Exported symbols/descriptors, all `unsafe` and native pointer/length paths, bounds/lifetimes/threading/error/panic review tied to candidate | NOT RUN |
| 04 | Signing and release access | Authorized owner’s sanitized config/history/use and CI/release-access disposition; signer identity from receipt 01 | NOT RUN |
| 05 | Dependency and provenance | Gradle/Cargo/gitlink/prebuilt inventory, lock/source hashes, licenses, vulnerability findings, SBOM and attestation | NOT RUN |
| 06 | Package surface | Compiled manifest per supported flavor, permissions, exported components/providers/intents/grants, documented baseline deltas | NOT RUN |
| 07 | Diagnostics and privacy | Synthetic enabled/disabled/clear/export/error cases; sanitized retention, redaction and exception-path evidence | NOT RUN |
| 08 | I09 network matrix | R01–R16 timestamps, network/app state, three fresh-marker repeats per locked interval, misses and sanitized logs | NOT RUN |
| 09 | Account privacy under network lifecycle | Synthetic owner changes, logout/relogin, stale callback rejection at effect boundary, cleanup result and sanitized receipt | NOT RUN |
| 10 | Reducer differential | Matching Java/Kotlin and Rust inputs/outputs, ordering/errors/cancellation/intent results, malformed and overflow cases | NOT RUN |
| 11 | Storage effects | Isolated SQLite/preferences operations, single-writer mapping, retry/idempotency and no duplicate side effects | NOT RUN |
| 12 | Crash/restart/rollback | J07 injected crash points, post-restart database/preferences state, install-over/rollback artifact identities and canaries | NOT RUN |
| 13 | Native package compatibility | Per-flavor APK ELF inventory/build IDs/dependencies, ZIP and ELF alignment, required page-size runtime load/install observations | NOT RUN |
| 14 | Findings register | Stable finding ID, source/artifact identity, severity, evidence, owner, disposition, remediation and retest receipt for every finding | NOT RUN |
| 15 | Reviewer record | Named independent reviewer, review date, exact candidate hash, scope, exclusions and signed dated disposition | NOT RUN |

## Evidence rules

- Do not infer an executed result from a plan, source audit, fixture, command recipe or empty receipt template.
- Preserve failed, interrupted and excluded runs with their reason; do not merge receipts from different APK hashes.
- Keep unverified rows marked **NOT RUN** until the receipt exists and is bound to the candidate.
- Signing/configuration triage is owner-led and private; record only a sanitized disposition here.

## Current register

| Candidate APK SHA-256 | Source tree/submodules | Reviewer | Date | Receipts attached | Open findings |
|---|---|---|---|---|---|
| NOT AVAILABLE | NOT FROZEN | NOT ASSIGNED | NOT RECORDED | 0 / 15 | NOT CREATED |
