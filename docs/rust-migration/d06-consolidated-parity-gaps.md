# D06 consolidated parity gap map

**Disposition: PARTIAL / NOT DIFFERENTIALLY VERIFIED.** This consolidates the D01 source spot-check, D02 runner/fixture inventory, D05 lifecycle matrix, and D06 candidate/tie reviews. No tests, builds, or device runs were performed.

## What the current evidence establishes

- The Java helper source and the locally modified `MusicLibraryFilterTest` are separate evidence. The test has helper-level cases for categories, grouping, query, downloads, null metadata, Unicode, duplicate source IDs, and local request tokens, but has not run here and is not a preserved pre-change output corpus.
- The host runner is `bash Tools/player-tests/run-library.sh`. Its prior attempt stopped with exit 127 because `java` was unavailable. It compiles the helper/test and parses the dialog source; it does not exercise the Android dialog, JNI, or Rust candidate.
- The Rust candidate broadly models filtering, groups, downloads, and stable source order for equal keys when snapshot and project categories agree. Its API does not encode Android click/cover behavior, UI states, account ownership, or a bounded FFI contract.

## Concrete blockers

| Area | Current finding | Required evidence before D06 can pass |
|---|---|---|
| Sort tie | Java's purported artist tie case calls snapshot with `ALL`, so it tests source order without sorting. Rust's tie case uses `ALBUMS`; it is not the same input or comparator. | Java and Rust `ARTISTS` cases on identical unsorted inputs, with stable fixture keys and full ordered output comparison. Correct/freeze the Java fixture and run it on JDK 17. |
| Corpus | No frozen Java-produced expected-output corpus or shared fixture digest is present. | Versioned inputs, expected Java outputs, source hashes, fixture hashes, exact commands/exit codes, and per-case comparison results. |
| Unicode/comparator | Rust lowercases Unicode strings before ordering; Java uses `String.CASE_INSENSITIVE_ORDER`. The behavior is not equivalent by proof. Whitespace trimming differs for non-ASCII spaces. | Source-pinned vectors for ASCII, dotted/dotless I, Є/Ґ, ß, supplementary/surrogate and combining-mark cases, plus Java/Rust results. Preserve Java ordering as owner if exact parity is not established. |
| Snapshot contract | Rust snapshot category is independent of project category; mismatches can drop album metadata. Java null normalization is not representable in Rust's non-null `String` input without an explicit conversion rule. | Freeze category pairing, null/empty normalization, and field inclusion rules in the shared input schema. |
| Bounds/errors | Input, query, and output are unbounded; there is no typed error contract. Group count uses `usize` while Java uses signed `int`. | Define limits and overflow/error behavior, then compare below/at/above-boundary outputs. |
| Production row behavior | Candidate records do not establish Java row/diff identity, click target, queue action, cover decisions, or account/dialog collisions. | Owner-backed row identity/content and click-to-source mapping receipts using the actual Java adapter boundary. |

## Required sequence

1. Restore/provision JDK 17, run the host runner, and capture its complete output and exit status for the exact dirty tree and source hashes.
2. Fix the `ALL` versus `ARTISTS` fixture mismatch and freeze Java-generated canonical outputs with stable fixture keys. Preserve the test source hash because the working test differs from the baseline blob.
3. Add a shared-input Java/Rust differential for categories, groups, query, downloads, duplicate IDs/references, null/empty metadata, sort ties, Unicode, and bounded/error cases.
4. Only after D06 parity, D02/D05 lifecycle evidence, A06/B05 bounded ABI, and C07 bridge-inclusive cost evidence pass, consider integration through D07. Until then keep Java authoritative.
