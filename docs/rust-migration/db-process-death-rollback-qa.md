# J07 — DB/process-death rollback QA

**Status: NOT RUN.** This is a synthetic test design based on I06's candidate fixture and J02's install-over prerequisites. The expected outcomes below are proposed invariants, not verified SQLite or Android behavior.

## Inputs and boundary

- Fixture: `Tools/rust-migration/fixtures/storage-transactions.json` (five candidate scenarios; explicitly not an observed contract).
- Data ownership: `docs/rust-migration/DATA_CONTRACT.md` says `MessagesStorage` is the SQLite writer, WAL is used, account slots own storage instances, and cross-store restore is not assumed atomic.
- Install baseline: `docs/rust-migration/install-over-baseline.md` requires exact signer/package-compatible artifacts, synthetic canaries and `install -r`; no APK/device receipt exists.
- The I05 Rust reducer is a separate pure candidate and must not write storage or execute effects. J07 covers the legacy storage owner and restart/install behavior, not reducer-only unit tests.

## Test matrix

| Case | Injection point | Required observation after recovery | Evidence required |
|---|---|---|---|
| J07-1 SQLite transaction before commit | Kill the dedicated test process after row update but before commit | Old row/revision remains; no partial row visible; DB opens and integrity check succeeds | Synthetic DB seed digest, kill marker, reopen query receipt, `PRAGMA integrity_check` output |
| J07-2 commit before caller acknowledgement | Kill after commit and before ack; retry the same synthetic operation | New row/revision visible exactly once; retry is idempotent | Operation ID/revision before and after, duplicate-count assertion, process/log receipt |
| J07-3 process death after committed write | Kill immediately after commit, cold restart | Committed canaries persist; no schema reset or account-owner reassignment | Before/after canary digest and schema version, exact APK/device identity |
| J07-4 account switch during in-flight read | Begin A/gen N read, switch to B/gen N+1, release A result | Late A result is discarded; B canaries stay unchanged | Test event trace, owner/generation at apply boundary, A/B canary digests |
| J07-5 repeated cleanup/logout | Repeat synthetic account cleanup, then reopen another slot | Operation is idempotent; no cross-slot residue | Slot IDs/generation markers and storage canary digests only; no row dumps |
| J07-6 prefs/SQLite restore split | Crash between existing restore stages | Do not assume cross-store atomicity; recovery must match a source-verified existing policy. If no policy exists, record failure/open design issue rather than inventing repair | Exact stage marker, prefs/db synthetic revisions, observed recovery path |
| J07-7 install-over rollback | Baseline → candidate `install -r`, then only a supported same-signer/version-compatible rollback path | Package/signature accepted; synthetic settings and storage canaries preserved; no unsupported downgrade trick | Both APK hashes/cert fingerprints, install outputs, canaries and rollback result |

## Harness rules

1. Generate isolated synthetic SQLite files and preferences in a dedicated test application/process namespace. Do not open or copy owner databases, production profile files, signing material, or account backups.
2. Run one deterministic scenario per fresh fixture. Preserve fixture generator seed/version and hash; keep logs filtered and redact account-like identifiers.
3. Inject process death from an external harness at explicit markers. A thrown exception or orderly close is not equivalent to process death.
4. On reopen, use the actual app storage owner and real schema migrations. Record storage version before/after; never reset schema to make the test pass.
5. Assert state through bounded synthetic canaries and counts. Do not export raw DB contents.
6. Keep candidate expected values separate from oracle results. First verify each expectation against existing Java/SQLite behavior; only then promote it to a parity requirement.

## Current blockers

- No connected ADB device is recorded; J02 says install-over was not run.
- No exact baseline/candidate APK is available for signer/package verification (B04 partial).
- `storage-transactions.json` labels its expected values as candidate contract; no Java/SQLite oracle run is attached.
- No receipt establishes kill-point hooks, recovery policy for multi-store restore, or crash behavior across every historical DB migration.

## Receipt template

For each case capture: case ID; source and fixture SHA; exact APK SHA/package/version/signer; device model/API/build fingerprint/ABI; command/test name; injected marker and kill method; pre/post schema and synthetic canary digest; stdout/stderr or test report; pass/fail; skipped scope; reviewer. Keep missing fields `NOT RUN`.

**J07 verdict remains NOT RUN** until the cases execute on an isolated synthetic fixture with exact app artifacts and receipts. These plans do not authorize a DB schema change, new writer, backup mutation, or real-account test.
