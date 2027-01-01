# H10 domain reducer gate checklist

**Status: NOT READY / NOT SATISFIED.** This checklist is a proposed order for a future isolated reducer integration. The Rust reducer remains a synthetic model; no app wiring or security clearance is implied.

| Gate | Required evidence | Present state |
|---|---|---|
| H10.1 Select a real operation | Name the Java/Kotlin reducer owner, input event, state fields, result/error semantics, and one effect executor/queue. Mark unsupported synthetic fields explicitly. | I04 traces are synthetic; `refresh_projection` has no production mapping. |
| H10.2 Freeze identity | Identify account-slot source and a real lifecycle-generation owner/increment point. Keep slot, user identity, request generation and lifecycle epoch distinct. | Inspected owners expose slots and user identity; no general shared lifecycle generation is established. |
| H10.3 Pin the oracle | Freeze source/tree and fixture hashes; obtain immutable Java/Kotlin outputs and canonical encoding. Compare the same inputs and ordered observations through legacy and candidate. | No shared oracle runner or Java-produced frozen output. D02 is unrun. |
| H10.4 Resolve reducer semantics | Decide and differentially cover conflicting held revisions, duplicate revision/event IDs, cancellation, stale owner, retry, restart, malformed input and integer overflow. Compare complete state, errors, ignored/held ordering and intents. | Static review found candidate risks; no Java differential. |
| H10.5 Freeze the boundary | Specify exact facade/JNI descriptors, exported symbols, struct sizes, bounds, ownership/lifetimes, threading, cancellation and status codes. Inventory all `unsafe` crossings. | A06/B05 are proposals; no reducer bridge or candidate DEX/symbol receipt. |
| H10.6 Keep effects single-owned | Map each allowed intent to exactly one existing Java/Kotlin method and queue. Revalidate owner/lifecycle immediately before dispatch; prove no Rust/adapter SQLite or external side effects and no duplicate dispatch on retry. | I07 is a contract sketch; production executor mapping and generation token are not established. |
| H10.7 Verify real storage | In a dedicated synthetic app-data namespace, run real `MessagesStorage` SQLite/WAL and preferences operations, reopen/migration cases, and record store-local results separately. | I06 uses an in-memory model; it is not SQLite evidence. `applyBackup()` spans stores and is not atomic. |
| H10.8 Verify crash and rollback | Add deterministic test-only kill barriers at named write/restore boundaries; exercise J07 crash-before/after-commit, restart, owner-switch, repeated cleanup, split-store and install-over cases. Bind every receipt to exact APK/device identity. | J07 has seven planned cases, all NOT RUN; no APK/device or deterministic barriers. |
| H10.9 Compare final surfaces | Against the same frozen baseline/candidate, diff ABI/descriptors, symbols, localized strings/resources, routes, package/privacy behavior and every delta. | H08/H09 are source-only; no candidate-bound compiled diff. |
| H10.10 Independent review | Attach source/tree/submodule and APK hashes, sanitized findings/dispositions, owner-led signing triage and a named independent reviewer’s dated decision. | I10 explicitly remains BLOCKED / NO FINAL CLEARANCE; all 15 reviewer receipts are NOT RUN. |

## Stop conditions

- Do not connect the reducer to production effects until H10.1–H10.6 have source-backed contracts and same-input differential receipts.
- Do not use candidate-only unit tests or fixture expected JSON as a Java/Kotlin oracle.
- Do not infer generation safety from an account slot, user ID, request-local counter, or list-load token.
- Do not claim SQLite recovery from an in-memory model, or cross-store atomicity from one store’s successful write.
- Keep Java/Kotlin storage and effect owners authoritative until the frozen candidate passes all gates and I10 has an independent disposition.

## Current blockers

The checkout lacks Java/Gradle/Android build tools and a connected device; CI #315 APK bytes are unavailable. Therefore the oracle, bridge/DEX, live SQLite, process-death, install/rollback and exact-APK receipts cannot be collected here. H10 remains **NOT SATISFIED** and I10 remains **BLOCKED / NO FINAL CLEARANCE**.
