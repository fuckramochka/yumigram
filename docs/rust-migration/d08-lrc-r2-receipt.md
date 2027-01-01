# D08 R2 — compact lyrics wire and actual host JNI receipt

Baseline: exact R1 commit `f04ace45b68add2621f5ff475fdb7a090ba56f4c`.
R2 preserves the existing `LrcParser` public facade, UTF-16 word positions,
cue ordering, repeat timing, and repeated-cue word-list identity. It replaces
only the experimental Rust response payload, not any player/UI owner, network,
lyrics repository semantics, Android signing, or account state.

## Wire and ownership

The existing ABI v1 exports and JNI allocations/free contract remain unchanged.
R2 emits `LRC2` (little endian): identical grouped rows and cue records to
`LRC1`, but each timed word is exactly 16 bytes (`i64` unclamped time,
`u32` UTF-16 start and end) rather than duplicating the word's UTF-8 byte
length and text. Rust holds positional records while building one cleaned row,
trims only scalar-aligned bounds, and no longer allocates one String per timed
word in the production parse. Java decodes the row once and reconstructs the
word text from its validated UTF-16 range. Strict malformed-output rejection,
256 KiB input, 4 MiB output, 5,000-cue limit, legacy fallback and no partial
publication are retained. The new Java decoder also accepts `LRC1`; older
Java sees an unknown `LRC2` magic and uses legacy safely. Normal builds still
use the original parser: QA experiment selection is unchanged.

## Executed check (2027-01-01 UTC)

`Tools/rust-migration/check_lrc_r2_comparison.sh` completed exit **0**. It
snapshots the exact committed R1 Rust and Java sources plus the current R2
sources, builds distinct release Rust aggregate objects and the actual JNI C
wrapper; runs differential tests in separate JVMs with `-Xcheck:jni`; and
runs paired end-to-end timings in one host JVM with separate class loaders
and native library paths. Rust/Cargo 1.99.1, OpenJDK 21 host runtime/compiler,
Java 17 source/target flags (host lacks ct.sym for `--release 17`), official
OpenJDK JNI headers, release opt-level 3/fat LTO and C `-O3`.

Source hashes of the timed LRC candidate:

- Rust `lrc.rs`: `ff0bd8ed31a618c1b18081b9bc802ef60f561a5b3de4d1dad97e1652db731ae1`
- Java `LrcParser.java`: `bbd17f538abc4f3757c3a584904ab3fdb5e4e1b516f6ed7b6c929232ba796528`

| Exact parser/native pairing | Result |
|---|---|
| R2 Java with R1 native/oracle | 345 paired actual JNI cases; 83,137 compared occurrences, 123,801 words, 1,003,984 assertions |
| R2 Java with R2 native/oracle | 345 paired actual JNI cases; 83,121 compared occurrences, 123,801 words, 1,003,872 assertions |
| R1 Java with R1 native | Native LRC1 accepted, exact cue/word/alias parity |
| R1 Java with R2 native | Native LRC2 proven, correctly falls back to identical legacy behavior |
| R2 Java with R1 native | Native LRC1 accepted, exact cue/word/alias parity |
| R2 Java with R2 native | Native LRC2 accepted, exact cue/word/alias parity |

Counts differ because rejected truncated-wire prefix tests use different
payload lengths, not because a timed cue/word differs. Direct Rust LRC unit
tests: 4/4 passed (`cargo test ... lrc::`), including dense repeated cues,
exact bounds, malformed UTF-8, source-value parity and compact scalar ranges.
Scoped compilation of the actual Android instrumentation source against API36
`android.jar`, AndroidX monitor and JUnit jars passed. This is not an
instrumentation APK or a device-run result.

## Diagnostic paired host performance

Synthetic 5 timed words per row, counterbalanced R1/R2 pairs, fixed 768 MiB
heap, actual Java `parse(input, true)` entry and native response verified by a
separate direct probe. Timings include UTF-8 snapshot, JNI and decoding.
The per-thread Java allocation counter excludes native allocations; none of
these measurements is mobile performance, battery, or real-device FPS proof.

| Rows | Input bytes | R1 → R2 wire bytes | R1 → R2 median/p95 ms | R1 → R2 median Java alloc bytes |
|---:|---:|---:|---:|---:|
| 100 | 11,214 | 21,610 → 15,209 | 0.624/1.400 → 0.419/0.896 | 284,288 → 159,400 |
| 1000 | 112,014 | 216,010 → 152,009 | 4.011/4.388 → 2.490/2.716 | 2,838,896 → 1,589,608 |

150 warmups/150 measured pairs at 100 rows; 100/100 at 1000 rows. Wire size
reduction 29.6% verified exactly against removed `(4 + UTF-8 segment bytes)`
records; Java allocated bytes ~44% lower, and these host-run median times
~33%/38% lower. Host load and JVM heuristics vary; do not promise these gains
on Android. No native allocator counter was used.

## Remaining gates

Build the full pinned aggregate and application, then test actual matching
ARM64 native archive and original stale archive on the same device. Select
`-e yumiRustLrc present -e yumiRustLrcWire 2` to require new actual native
capability, `present` + `1` for a previous ABI-compatible LRC1 archive, or
`absent` for old archive without the bridge. Physical playback/lyrics load,
seek, repeated cues, track changes, UI smoothness, and real device memory,
CPU and energy A/B remain **not run**. Keep default selection off until
qualification passes; no claim of full app rewrite or default native route.
