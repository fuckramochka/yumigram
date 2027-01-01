# R5 — bounded in-place ID3 unsynchronization compaction

Exact prior source `a0be9d7bb1b9164866bfd9cf69fb9885a100a1de` (R4).
`ID3v2TagHeader.tagBody` (v2/v3 unsynchronization flag) and
`ID3v2TagBody.frameBody` (v4 frame-level flag) each implemented an identical
byte-at-a-time in-place loop, potentially scanning large attached-picture,
lyrics or private-frame metadata. `ID3v2Info`/`MP3Info` and `AudioInfo` remain
the original callers. R5 merely replaces those two exact loops with a shared
optional helper; the native path is justified by actual host measurements
of raw compaction and both original tag/frame owners. This affects only
flagged ID3 data, not every music file, and is not a device-profile claim.

## Exact semantics and ownership

- The existing algorithm removes zero only when the **previous original byte**
  was `0xff`. A skipped zero resets that state, so `ff 00 00` removes only
  the first zero. Output is the precise compacted prefix in the same array;
  every byte at or beyond the compacted length stays as in the original Java
  loop. This is not a different ID3 spec implementation or a decoder rewrite.
- Rust scans eight-byte words using byte-zero lane detection on `!word` and
  `word >> 8` to find possible `ff 00` pairs. False-positive candidate lanes
  fall back to scalar processing of that captured eight-byte chunk. A previous
  `ff` state carries across blocks; the tail is scalar. Fast blocks copy only
  when already shifted, always into the earlier prefix. No new I/O, parsing
  metadata strings, decompression, encryption handling or codec ownership.
- JNI optional export `yumi_core_id3_unsync_v1` (existing ABI v1) uses bounded
  native scratch with `malloc`, `GetByteArrayRegion` and no GC-critical pin or
  retained state. A successful result publishes only the compacted prefix with
  `SetByteArrayRegion`; if no deletion, no copy back is required. A failed
  allocation, missing/mismatched JNI/native capability, invalid size, or
  rejected/invalid native result never modifies the caller array. Java retains
  the original exact fallback. Native transient scratch is limited to 8MiB,
  and the Java selection starts at 4096 bytes. Below/above these thresholds
  or normal builds use the original Java loop. No RAM saving is claimed;
  transient native storage is a deliberate throughput/safety tradeoff.
- Original `ID3v2TagHeader` and `ID3v2TagBody` source diff verified to consist
  only of replacing identical old loops with helper invocation. File bytes on
  disk, header/flag/unsync rules, `ByteArrayInputStream`, `InflaterInputStream`,
  frame/stream positions, errors, ownership and all user metadata remain with
  original Java classes. QA-only `BuildConfig.YUMI_CORE_QA_EXPERIMENT` selection;
  ordinary release remains Java. No changes to patch/download signature checks.

## Executed exact host evidence

`Tools/rust-migration/check_id3_unsync_r5.sh` snapshots candidate code and
exact R4 original Java classes (package-renamed solely for side-by-side
comparison), validates both original loop bodies equal the moved Java fallback,
builds exact R4+ID3 isolated fat-LTO aggregate and production C JNI, then runs
actual present, missing and mismatch modes under separate `-Xcheck:jni` JVMs.
Pinned Rust/Cargo 1.99.1, JDK21 host runtime/compiler with source/target17 flags
(scope host lacks ct.sym for --release17), real OpenJDK JNI headers, C -O3.
No Android APIs are mocked in the pure tag/frame owner tests.

| Mode | Raw cases | Complete raw prefix/tail bytes | Actual tag/frame owner cases | Assertions |
|---|---:|---:|---:|---:|
| Actual native present, QA default on | 164,141 | 78,434,191 | 352 | 656,921 |
| Exact old R4 ABI-v1 archive (ID3 symbol absent) | 1,877 | 1,359,414 | 184 | 7,698 |
| Absent Rust ABI/symbols | 1,877 | 1,359,414 | 184 | 7,698 |
| ABI mismatch with aborting native symbol (never entered) | 1,877 | 1,359,414 | 184 | 7,698 |
| Compatible mock intentionally mutates scratch and returns negative/overflow result | 1,877 | 1,359,414 | 184 | 7,698 |
| JNI library not loaded | 1,877 | 1,359,414 | 184 | 3,939 |
| New native present, ordinary default off | 1,877 | 1,359,414 | 184 | 7,697 |

Raw comparisons include all short `{0,1,ff}` combinations up to length10,
all 65,536 byte-pair combinations placed across two eight-byte block
boundaries, randomized data, zero-free and dense FF00 data, exact whole-array
bytes including tail, 4KiB threshold boundaries, max8MiB, above-limit and
null rejection. Both direct native results and actual selected wrapper are
compared; mock-ABI mode verifies rejected scratch never changes the original
Java array. Original v2/v3 entire tag and v4 frame owners compare parsed bytes,
positions, remaining length and trailer availability, including raw/flagged,
compression, encryption rejection and truncation. Two Rust unit tests also
passed (exhaustive short/cross-block and thousands of randomized arrays, FFI
bound rejection and zero-tail state). All synthetic metadata bytes only.

## Diagnostic host timing (final scratch JNI)

Counterbalanced actual Java / QA Rust host samples, fixed768MiB JVM heap;
raw compaction timing includes JNI scratch allocation/copy/compaction/copyback
but excludes restoration clone of both inputs. Full tag/frame owner timings
include constructing original parser, its byte allocation, reading and output
prefix read. Warmup/sample counts 100/200 for ≤256KiB; raw30/60 and owner20/50
for ≥1MiB. Existing Java path consumes essentially the same Java heap bytes;
Rust introduces bounded native scratch. Host load is variable and these are
**not measured Android media load, playback, PSS, battery or app-wide gains**.

| Synthetic sizes | Full Java tag median/p95 µs | Full Rust tag median/p95 µs | Full Java frame median/p95 µs | Full Rust frame median/p95 µs |
|---:|---:|---:|---:|---:|
| 4KiB | 40.43 / 94.62 | 13.74 / 33.59 | 35.81 / 120.29 | 7.55 / 35.71 |
| 64KiB | 84.75 / 218.07 | 61.45 / 146.87 | 110.21 / 208.23 | 60.35 / 152.43 |
| 256KiB | 241.19 / 286.96 | 152.39 / 198.90 | 363.90 / 507.02 | 148.92 / 266.68 |
| 1MiB | 1263.59 / 1649.03 | 784.54 / 1097.03 | 1510.71 / 2072.47 | 685.10 / 994.25 |
| 4MiB | 4471.33 / 7884.50 | 3157.80 / 7413.99 | 7362.75 / 9267.17 | 3451.02 / 3921.49 |

For the raw sparse/random 4MiB corpus median 3302–3633µs→1547–1673µs;
worst dense alternating `ff 00` case 2820→2645µs (small benefit), thus no
universal 2× promise. Actual metadata frequency and device performance remain
unknown. No codec, artwork pixel, lyrics text or media data format changed.

## Integration markers and device gate

Register `pub mod id3_unsync;`, compile `yumi-core/bridge/id3_unsync_jni.c`,
keep the optional `yumi_core_id3_unsync_v1` in existing aggregate prelink and
qualification manifest, keep JNI Java `Id3Unsynchronization.nativeCompact(byte[])`
under exact R8 rules. Standalone header `id3_unsync_bridge.h`. Full native
aggregate/application build is a separate integration step.

Actual `Id3UnsyncRustInstrumentedTest` source compiled with Android API36 and
AndroidX monitor/JUnit. Run `-e yumiRustId3 present` in matching isolated
`-PyumiCoreExperiment=true` ARM64 build; use `absent` for old/incompatible
archive. Direct native probe, full-array equality, source boundary/trailer
semantics and actual Android tag/frame owners on synthetic fixtures. Physical
run, realistic media imports, cover decode, process memory and owner performance
remain **not run**. No default native enablement or complete app rewrite claim.

Frozen production SHA256:
- Rust `id3_unsync.rs` `1a3760e3f53e3910137f5c908e4c360345a3df915f5de3e4d90c58ef76728b61`
- C `id3_unsync_jni.c` `0d9ee6d7c2f70af735505cfabdb24a39cc5404e412176ae3f1195d8ae04c3d29`
- C `id3_unsync_bridge.h` `960b651d7b9bda2b97808da026e1ab6bc2893d617be43e8ed13d08ad6698d5cb`
- Java `ID3v2TagHeader.java` `d5b5f36e63b89542f0813faaaf7aac9f69aa17e6c32f740305710209707ad76e`
- Java `ID3v2TagBody.java` `f2d53704d564e87013895384b9ca2e874c7779dd5531d0f2b4a2fc36c10b7ecb`
- Java `Id3Unsynchronization.java` `e417c7d10425746b77f268bf81b9235b91e97ed00e7cc0c2b29c4d99fbaa185a`

### Scoped Android ELF receipt

Final run `ID3_BENCHMARK=false ID3_NDK_ROOT=<android-ndk-r27c>` completed
**exit 0**. All seven JVM modes and two Rust tests reran green from the exact
frozen source hashes. Real NDK27.2.12479018/API21 clang, isolated exact R4+ID3
fat-LTO aggregate, original prelink/localization and exports map, full LTO,
`--no-undefined`, simulated established JNI lifecycle strong anchor, actual
production C wrapper/scratch allocation and 16KiB page layout.
**16/16 scoped shared ELF links passed** (`present`, `absent`, `mismatch`,
`reject` for each of four Android target ABIs). All present prelinked archives
retained exact optional Rust symbol; linked ELF exposed the single expected
JNI method and hid the internal Rust symbol; missing mode retained correct
weak undefined linkage. All 52 PT_LOAD segments were 16KiB compatible. Mock
reject/mismatch runtime behavior is independently proven in host tests, not
executed on Android. This is not full app link or APK/device acceptance.
