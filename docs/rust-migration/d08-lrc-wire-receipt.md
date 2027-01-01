# D08 — wired LRC1 candidate and parity receipt

Baseline: optimization commit `95edd4fe34b30ccc1e70583fba4dc9f607b48f76`.
The historical D08 gap audit remains useful for the old isolated candidate.
This slice adds a real, versioned native route to the existing `LrcParser.parse`
facade while retaining Java as the default and fall-through authority.

## Contract

- Native input is an immutable UTF-8 snapshot, at most 262,144 bytes. Java
  rejects unpaired UTF-16 surrogates before encoding and uses the original parser.
  Legacy is also used for null, oversized input, missing library/symbol,
  incompatible ABI, rejected input, missing response, or invalid output.
- Wire `LRC1` is little endian, at most 4 MiB: magic u32; group count u32;
  each group contains byte-length-prefixed UTF-8 clean line text, signed word
  count (-1 for null), and word records (unclamped time i64, UTF-16 start/end
  u32, length-prefixed UTF-8 segment); then cue count u32 and cue records
  (clamped line ms i64, repeat offset ms i64). Empty valid result is an eight-byte
  header and zero groups; no partial output on failure. Java stable-sorts lines
  after decoding the row groups and shares the same mutable word ArrayList
  across repeated cue siblings, per the original API. The isolated Rust
  convenience `parse` API is value-based; the production wire is grouped.
- Java validates length/count/time/index/text/UTF-8/end-of-buffer, with 5,000
  cue reset semantics. Rust tracks UTF-16 units incrementally, avoiding prefix
  rescans for each word; trimming clips only the affected word segment. Existing
  Java active-line/active-word lookups, track query normalization, lyric fetching,
  player lifecycle and playback clocks are unchanged.
- Native bridge selection is explicitly QA opt-in. The shipping default remains
  Java; `LrcParser.parse(input, useRust)` takes an immutable per-call selection,
  with no global mutation or persisted setting. Actual `ArtworkManager` import
  validation and `LyricsRepository` embedded/imported/fetched parser calls pass
  `BuildConfig.YUMI_CORE_QA_EXPERIMENT` (explicit `-PyumiCoreExperiment=true`).
  No per-word JNI calls or account data logging. No decoder/network/media state
  moved.

## Executed source/host evidence

JDK 21 host compiler with Java 17 source/target compatibility flags (SDK wrapper
because the host compiler lacks the `--release 17` ct.sym); pinned Rust 1.99.1
from the verified toolchain.

- `Tools/rust-migration/check_lrc_differential.sh`: exit 0. Existing Java
  property tests: 8 fixed seeds, 1,008 timed occurrences, all four 256 KiB
  stress cases. Actual Java/Rust differential: 345 paired source-derived and
  synthetic fuzz cases, 55,458 compared occurrences, 82,534 compared words,
  669,899 assertions. Includes original JUnit parser fixture shapes, UTF-16
  graphemes/surrogates, malformed timestamps, mixed newlines, exact offset
  grammar, clamping, stable sorting, 5,000/5,001 cue limits, dense karaoke,
  alias identity, adversarial wire length/magic/UTF-8/trailing bytes and fallback.
- Exact same differential with real host JNI old/new libraries (separate JVMs):
  each passes 345 direct JNI cases and 1,003,919 assertions, 83,128 occurrences,
  123,801 words. New/present direct JNI bytes equal standalone Rust wire; old/
  absent weak-symbol native returns null and actual app entry returns Java.
  Direct JNI invalid UTF-8 and over-bound input are rejected. These are host
  JVM/host C++/Rust symbols, not Android linking or on-device smoke.
- `cargo test --offline --locked --manifest-path TMessagesProj/jni/yumi-core/Cargo.toml`:
  18/18 passed at this source snapshot including 3 direct LRC tests and other
  candidate kernels (other slices can add more tests). LRC wire bound test checks
  exact/below buffer limits, invalid UTF-8, overflow, grouped repeated cue
  payload versus expansion. `cargo build --offline --locked --target aarch64-linux-android
  --manifest-path TMessagesProj/jni/yumi-core/Cargo.toml`: exit 0 (Rust rlib
  cross-target, not a linked Android APK).
- Scoped Java compilation of the supplied instrumentation test against Android
  API 36 and narrow test-platform/JUnit stubs: syntax and Android API checks pass.
  Full instrumentation compilation/device execution not performed.

Reproduce pure Java/Rust differential using `JAVAC` / `RUSTC` overrides if
needed; to include actual host JNI, pass its absolute path and `present` or
`absent` mode to the script. A strictly separate process for each mode is required.

### Diagnostic host end-to-end timing

Synthetic 5 timed words/row, JDK21, fixed 512 MiB heap, counterbalanced
alternating baseline/candidate pairs, all marshalling and decoding included.
Real present host JNI library (release Rust opt-level 3/fat LTO, host C JNI wrapper unoptimized); non-null direct native probe outside timings.
Measurements are a single host process run, not Android/device evidence.

| Rows | UTF-8 input / output wire bytes | Warmup / samples (pairs) | Java median / p95 ms | JNI median / p95 ms |
|---:|---:|---:|---:|---:|
| 100 | 11,214 / 21,610 | 100 / 120 | 1.310 / 2.129 | 0.525 / 1.178 |
| 1000 | 112,014 / 216,010 | 60 / 80 | 5.741 / 15.596 | 2.227 / 4.667 |

Benchmark source: `Tools/player-tests/LrcRustHostBenchmark.java`. Compile with
actual `LrcParser.java` then pass the absolute host present JNI shared library.
No production gain, mobile FPS, startup, battery, or release claim follows from
these host-only results.

## Remaining gate — device

Use an approved isolated ARM64 debug target, with matching native opt-in
build/ABI. Instrumentation test:
`org.telegram.ui.music.LrcRustInstrumentedTest`, AndroidJUnitRunner arguments
`-e yumiRustLrc present` for new matching native or `-e yumiRustLrc absent` for
old prebuilt. Without the argument it is intentionally skipped. The test probes
the real native method directly (present cannot silently pass via Java), then
calls the real parse entry with an explicit per-invocation candidate selection
and checks the separate legacy default. Build the new candidate with explicit
`-PyumiCoreExperiment=true` so actual owner paths also select the bridge when its
versioned symbols are available. Verify old/new on separate process/build as appropriate.
Full Android link, APK, actual device parity/Perfetto/median/p95, on-device
lyrics load/seek/repeat/track-switch/visual controls and owner lifecycle remain
NOT RUN; no default activation or legacy retirement.
