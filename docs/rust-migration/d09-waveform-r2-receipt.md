# D09 R2 streaming waveform performance follow-up

Exact comparison base: R1 `f04ace45b68add2621f5ff475fdb7a090ba56f4c`.
This changes only the pure Rust streaming accumulator and preserves its C ABI
state layout, admission/status, C normalization, byte packing, decoder count
and JNI ownership. No flag, decoder, or C ABI change in this slice.

- Ordinary nonwrapping input: handle at most one initial irregular interval;
  process whole fixed-stride groups directly. Keep the exact partial peak and
  advance the sample index by the entire count.
- After all 100 buckets are committed, do not read already irrelevant completed
  intervals; only the last partial interval can affect the caller-owned peak.
  Compute its length from the final wrapped index. If no boundary occurred
  in this chunk, retain the previous peak and reduce all new samples.
- For the ABI-permitted u64 wrapping case, keep the checked splitting path
  at each wrap/bucket boundary. A carried peak already at or above 32768
  cannot increase; this includes artificially high u16 seeds admitted by the
  existing ABI.
- x86/x86_64 reduce signed min and max, then do two scalar magnitude
  operations instead of SSE2 unsigned-max and ABS emulation per vector.
  ARM preserves the prior vectorizable absolute-value/unsigned-max loop.
  ARM64 optimized assembly still contains vector abs, umax and umaxv;
  compilation is not a measurement of CPU time on ARM.

## Correctness and compile receipt

```sh
python Tools/rust-migration/check_waveform_r2.py --no-bench
# Existing whole JNI waveform fixture:
python Tools/rust-migration/check_waveform_bridge.py
# Each applicable target (using the pinned 1.99.1 toolchain + target std):
cargo build --offline --locked --target aarch64-linux-android --lib --manifest-path TMessagesProj/jni/yumi-core/Cargo.toml
cargo build --offline --locked --target armv7-linux-androideabi --lib --manifest-path TMessagesProj/jni/yumi-core/Cargo.toml
cargo build --offline --locked --target i686-linux-android --lib --manifest-path TMessagesProj/jni/yumi-core/Cargo.toml
cargo build --offline --locked --target x86_64-linux-android --lib --manifest-path TMessagesProj/jni/yumi-core/Cargo.toml
```

The new executable extracts exact R1 waveform source from git and renames
only the two exported symbols for linking alongside the current source.
Compares the actual exported accumulate and pack entry points after every
synthetic decoder chunk, including zero-length input, arbitrary allowed
state fields, stride 1/2/3/u32::MAX, signed extrema, huge wrapped indexes,
bucket 99/100 transitions, invalid states/status and full output bytes.
Passed 12,000 initial/final state and packed result cases with 17,133,797
intermediate chunk-by-chunk state comparisons. All four Android-target pure
Rust libraries compiled successfully with the locked toolchain. No Android
native library link, APK, actual Opus decode, or device benchmark performed.

## Paired host benchmark (x86_64, Rust 1.99.1, opt-level 3)

```sh
taskset -c 8 python Tools/rust-migration/check_waveform_r2.py
```

Same deterministic decoded PCM per condition; bounded signed voice-like
envelope, two warmed implementations, seven rounds alternating order,
median elapsed milliseconds per repeated ABI accumulation+pack sequence.
Pinned to one allowed CPU on this host. Not end-to-end audio, JVM, playback,
battery or physical Android statistics.

| Fixture | Reps per round | R1 (ms) | R2 (ms) | R1/R2 |
|---|---:|---:|---:|---:|
| Synthetic 120 s PCM, 960 chunk | 300 | 0.455091 | 0.405721 | 1.12x |
| Synthetic 120 s PCM, 5760 chunk | 300 | 0.347745 | 0.266547 | 1.30x |
| Synthetic 30 s PCM, 65536 chunk | 1000 | 0.079916 | 0.063076 | 1.27x |
| Synthetic 100 ms PCM, 960 chunk | 100000 | 0.000990 | 0.000791 | 1.25x |
| Reported-short 10 s PCM | 1000 | 0.089632 | 0.009877 | 9.08x |
| Pathological reported stride 1 | 1000 | 0.447448 | 0.000569 | 786.53x |
| Huge reported duration, 960 chunk | 300 | 0.370975 | 0.297122 | 1.25x |

Unpinned exploratory runs varied substantially under concurrent workload:
the long and large-chunk ratios ranged from sub-1 to above 1.7. The
reported-short and stride-1 savings persisted because the completed
bucket state can skip provably irrelevant input. The pinned ordinary
results are a single host run, not a promise of a particular gain.
The production Rust path remains opt-in and requires actual decoder,
runtime, link and device A/B evidence before enabling by default.

## Independent R2 owner and actual decoder/JVM qualification

On 2027-01-02, the R2 caller ownership fix and optimized accumulator were
retested independently against exact R1. The production C JNI entry now
allocates a call-local 128 KiB PCM buffer in both legacy and experimental
backends; it does not reuse the former global `sampleBuffer`. A null
Java path returns null before invoking JNI.

| Gate | Result |
|---|---|
| Forced interleaved C decode consumption, exact R1 vs R2 bodies | R1 200/200 corrupted, R2 0/200 corrupted in each of legacy, missing-symbol and native modes |
| Full synthetic PCM/C/JNI exact-byte comparison vs original pre-R1 base | 7,974 default + 7,974 missing-symbol + 7,975 native = 23,923 comparisons passed, including mismatch and invalid state |
| Exact R1 vs R2 Rust accumulator state | 12,000 initial/final and packed results; 17,133,797 intermediate states passed |
| Per-stage fault injection on actual R2 C body | 320 legacy + 320 missing-symbol + 352 synthetic native bridge = 992 cases passed, no live tracked candidate allocations, no partial result publication or backend replay |
| Actual pinned Xiph Ogg Opus decoding and real host JVM JNI | 2,460 exact-byte baseline/current comparisons (615 each legacy, missing-symbol, ABI mismatch, ABI1 native); all passed with JVM `-Xcheck:jni` |

The owner comparison uses two real C threads and barriers to force the
previous shared PCM overwrite without introducing unsynchronized test-side
memory access. The allocation fault fixture independently fails each C
allocation, UTF acquisition, decoder open, first/second decode, Java byte
array allocation, and first/second accumulator or pack call; it counts acquire,
release, decode, bridge, and publish events and asserts all owned buffers freed.
It does **not** induce actual Android OOM.

The real Opus fixture links the exact repository gitlinks:
- `libogg` `be05b13e98b048f0b5a0f5fa8ce514d56db5f822`
- `libopus` `22244de5a79bd1d6d623c32e72bf1954b56235be`
- `libopusfile` `a55c164e9891a9326188b7d4d216ec9a88373739`

The fixture generates its own deterministic silence, signed transients and
variable-envelope noise; FFmpeg encodes these into Ogg Opus. It covers mono,
stereo and 6-channel inputs, tiny and multi-buffer recordings, chained
mono/mono and stereo/mono links, and malformed, truncated, and missing files.
Twelve valid files produced twelve distinct packed vectors; three invalid paths
returned null as expected. Eight JVM threads call the actual current C JNI
entry concurrently, comparing each result with a sequential exact-R1 output.
Four separately linked shared objects ensure the absent/ABI2/ABI1 modes are
distinguished. The ABI version is test-provided (ABI1 uses the real Rust
accumulate/pack symbols, ABI2 selects C fallback); 492 ABI probes were observed
in each of the two linked modes.

These tests preserve legacy `op_read` sample-count semantics even for
multichannel files; they do not change the waveform's legacy interpretation.
The real pinned Xiph test is a **Linux host** qualification, not a full
Android `tgnet`/native aggregate, signed APK or phone timing test. No claim
of on-device speedup or default activation follows from it.

### Reproduction

Use a standard Linux JDK with JNI headers, C compiler, Make, Git, FFmpeg
with libopus, Python 3, and pinned Rust toolchain:

```sh
# From repository root. Use a separate directory; do not modify app checkout.
python Tools/rust-migration/prepare_waveform_opus_host_deps.py /tmp/yumi-opus-host
python Tools/rust-migration/check_waveform_opus_jni.py --deps /tmp/yumi-opus-host
python Tools/rust-migration/check_waveform_concurrent_calls.py
python Tools/rust-migration/check_waveform_ownership_faults.py
python Tools/rust-migration/check_waveform_bridge.py
python Tools/rust-migration/check_waveform_r2.py --no-bench
```

If the host is a JRE with compiler module available but headers installed
separately, pass `--jni-headers /path/to/jdk/include`. Set `RUSTC` and
`JAVA_HOME` to the selected toolchains if they are not on PATH.
