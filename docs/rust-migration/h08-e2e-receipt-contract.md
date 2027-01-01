# H08 end-to-end receipt contract

**Current gate: NOT SATISFIED.** This contract states what one integrated settings, plugin, and updater receipt must bind. The existing H01–H06 artifacts are source inventories and preflight designs; no exact candidate APK, DEX/runtime dispatch result, or Android receipt is present. H07 has no Rust delta in the candidate, so record that absence and exercise the Java updater path unless a Rust delta is later included.

## Candidate identity, required on every receipt

- Source commit/tree identity and dirty-tree status; build workflow revision and exact command.
- APK byte length and recomputed SHA-256, package ID, version code/name, flavor/build type, ABI set, signer certificate digest and signing scheme.
- Device model, Android build/API, ABI, install state, test variant and start/end times.
- Fixture revision and hashes, test name/command, exit status, concise observed result, and artifact/log paths.
- Use the same candidate APK SHA across settings, plugin, and updater rows. Keep secrets, real account identifiers, and real plugin payloads out of fixtures/logs.

## Flow evidence

| Flow | Required observations | Evidence that is insufficient by itself |
|---|---|---|
| Settings and backup (H01/H03) | Exercise supported schema 1–11 import/export and malformed/unsupported cases with synthetic owner-scoped state. Capture before/after values for each store, retired privacy-key handling, account mismatch, preview/apply result, process interruption/reopen where supported, and rollback/preservation outcome. Record the exact fixture and checker/runtime commands. | Registry/schema inventory, parser-subset checker, stub-parser lifecycle checker, host parse, or a successful import without per-store before/after comparison. |
| Plugin facade (H02/H04/H05) | On the candidate, compare required JVM/DEX descriptors for the supported flavor/ABI with the approved baseline. Load/unload the synthetic plugin; exercise settings, actions, hooks, overloads, callbacks, error paths and stale callback handling. Record expected/actual values, counts, state preservation, and crash outcome. | Method-name `@joverride` checks, fixture method presence, overload count, or source signature review. These do not execute Chaquopy/JVM dispatch or inspect candidate DEX. |
| Updater (H06/H07) | Run the Java-owned path on the candidate with frozen valid and invalid fixtures. Record reconstructed byte count and SHA-256, base/target match, each rejection reason, cancellation/cleanup, URI/provider access, and installer handoff/confirmation result. Explicitly say whether a Rust delta is absent or present; if present, attach shared-vector Java/Python/Rust differential output. | Source tests not run, a protocol byte-vector alone, a successful handoff without installation outcome, or a Rust-kernel plan. Signer/package/version/ABI policy and installer ownership remain separately evidenced. |

## Receipt rows and verdict

Write one row per scenario, including skipped or failed scenarios:

`scenario_id | candidate_sha256 | device/API/ABI | fixture_hash | command/test | exit | observed_result | before_after_state | log/artifact_path | owner | status`

Each row is `PASS`, `FAIL`, or `NOT RUN`, with a short reason for `NOT RUN`. Missing fields or mismatched candidate identities leave the integrated verdict **NOT SATISFIED**. H08 passes only after all supported flows have candidate-bound runtime evidence and existing synthetic state is shown preserved; a source checker pass must never be promoted to an end-to-end result.

## Current blockers

- No candidate APK/DEX bytes or common SHA are recorded.
- Android build tools and an attached ADB device are absent in this workspace.
- H03 parser-subset and lifecycle scaffolding are unrun and are not equivalent to full multi-store import/export or crash-safety coverage.
- H02/H04/H05 checkers do not prove complete JVM descriptors, packaged dispatch, or native action/settings runtime behavior.
- H06 fixtures do not provide a shared executed corpus or candidate-bound installer result; H07 has no integrated Rust delta.
