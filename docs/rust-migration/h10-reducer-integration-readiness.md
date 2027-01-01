# H10 — reducer and final compatibility readiness

**Disposition: NOT READY / NOT SATISFIED.** The isolated reducer is synthetic candidate code, not an integrated application path. The final H10 ABI/localization diff cannot be completed against a frozen candidate because no reducer bridge or candidate APK is present. This report does not grant security clearance.

## Evidence crosswalk

| Area | Evidence present | Missing before H10 can pass |
|---|---|---|
| Reducer behavior | `Tools/rust-migration/i05-reducer/src/lib.rs` models owner/generation, revision ordering, duplicates, held gaps, flags/count, and pending effect intents. Its four unit cases are synthetic. | Derive matching traces from the current Java/Kotlin owner and run the same inputs through both implementations. Compare state, ignored/error outcomes, ordering, cancellation and intent list. Exercise overflow, duplicate revisions/event IDs, conflicting held revisions, restart and malformed inputs. |
| Bridge and ABI | No production reducer JNI/facade callsite is identified; existing A06 is a design contract. | Freeze exact proposed symbols, JNI descriptors, ownership, bounds, errors, threading and cancellation. Compare compiled descriptors and exported symbols with baseline; inspect all `unsafe` and JNI crossings on the exact candidate. |
| SQL and external effects | Rust reducer returns intents and contains no SQLite/network/UI executor. `MessagesStorage` remains the authoritative SQLite writer in the current design. | Map every intent to exactly one existing Java/Kotlin owner method and queue. Prove no Rust/adapter storage writes, no duplicate execution on retry, and stale-generation rejection immediately before each effect. Exercise real isolated SQLite/preferences operations; the synthetic I06 model is not SQLite evidence. |
| Account isolation and privacy | `security.md` specifies owner slot + stable ID + generation and stale-result rejection as design invariants. | Complete ownership map for preferences/files/plugins/wallet/native state; exercise account switch, logout, relogin into a reused slot, late callback, process death and repeated cleanup with synthetic data. Capture candidate-bound evidence that no stale result publishes state or causes an effect. |
| Device and process lifecycle | J07 has seven planned crash/rollback cases, all not run; no candidate APK/device receipt is available. | Run the aligned integrated scenarios on one exact candidate APK, record injected crash points and post-restart DB/preferences/state, and verify update/rollback behavior. Include device/API/build identity and sanitized logs. |
| ABI and localization final diff | H10 backlog asks for a final compatibility report with no removed descriptors/strings/routes and no unauthorized privacy behavior. H08/H09 have source-level planning/checks only. | Against the frozen candidate and baseline, diff exported descriptors/symbols, resources/localization strings, routes and privacy-sensitive behavior. List every delta with owner and evidence; assert no removals unless separately approved. |
| Security review | `i10-security-review-preparation.md` explicitly records **BLOCKED / NOT SATISFIED — NO FINAL CLEARANCE**. | Independent candidate-bound review, dated findings/dispositions, source and APK hashes, complete FFI/unsafe/package audit, runtime/parity receipts and owner-led signing triage. H10 is not a substitute for I10 clearance. |

## Required order

1. Keep Java/Kotlin reducer owner and SQLite writer authoritative. Do not wire the isolated reducer while I05 Java parity, I06 storage mapping, and J07 crash/restart evidence are absent.
2. If those gates become reviewable, specify a narrow facade and generate its ABI baseline before implementation. The reducer returns candidate state and intent data only; the existing owner validates generation and dispatches each effect.
3. Bind H08/H09/H10 and I10 receipts to the same frozen source tree and exact APK. Re-run the final ABI, localization, route, privacy and safety diff after any candidate change.

## Current decision

The Rust reducer is useful as a synthetic model only. There is no Java differential proof, no live SQLite proof, no device/process-death receipt, no production ABI to diff, and no completed privacy review. H10 remains **NOT SATISFIED**, and I10 remains **BLOCKED / NO FINAL CLEARANCE**. Absence of an integrated callsite is not evidence of parity or security.
