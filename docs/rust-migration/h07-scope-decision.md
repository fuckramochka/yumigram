# H07 — bounded delta kernel scope decision

**Status: NOT STARTED; no Rust slice justified yet.** H07 is optional in the backlog. The current updater already has a Python producer/oracle and Java reconstruction path; there is no captured profile showing that delta reconstruction is a bottleneck or that moving it would reduce a user-visible cost.

## Allowed boundary if reopened

Only the pure bounded YUMPAT01 byte reconstruction operation is a candidate: consume a patch and exact base bytes, enforce the existing format and resource limits, and return exact target bytes or a typed failure. Keep ZIP inspection/patch creation in Python; keep APK package, signer, version and ABI policy, private staging, cancellation/lifecycle integration, and Android installer handoff in Java/native Android owners. Rust must not authorize installation or claim APK authenticity.

## Evidence required before implementation

1. H06 freezes a shared synthetic golden corpus: exact header/patch bytes, expected reconstructed bytes, and malformed-input cases. Do not derive expectations independently in each implementation.
2. Run aligned Python and Java oracle suites against the corpus and record their receipts. Include wrong base, digest mismatch, truncation, unknown op, overflow/limits, under/overfill, cancellation, I/O failure and cleanup behavior. Unresolved oracle disagreement blocks H07.
3. State a specific measured reason to move this bounded operation, using the same exact APK/patch inputs and a reproducible baseline. Without a demonstrated cost or maintenance boundary, retain Java.
4. If approved, implement only the pure kernel with explicit byte and operation limits; add Rust results to the same differential corpus and require byte-for-byte output plus mapped error parity. Keep all Android policy and effects outside Rust.
5. Before wiring, show facade ownership, bounded memory behavior, cancellation mapping and fallback behavior. Before any retirement, require integrated Android update-flow receipts with a pinned candidate APK, signer/package checks, update-over-existing behavior and installer handoff confirmed by the user.

## Current blockers

H06 is an inventory and suggested fixture matrix, not an executed cross-language corpus. `Tools/test_yumpatch.py` and `Tools/updater-tests/DeltaPatchTest.java` describe useful coverage, but this task has no aligned Python/Java run receipts. No measured bottleneck or exact candidate APK has been supplied. Therefore H07 stays optional and deferred; H06 test plans do not count as H07 implementation or parity evidence.

## Evidence boundary

The H06 inventory says its Python and Java paths bind reconstruction to base/target sizes and SHA-256, and Java stages to app-private storage with cleanup. Those are source-inventory claims, not proof that the suites pass or that signed APK install behavior works. Preserve that distinction in any H08 integrated gate.
