# R3 — fused video-export PCM conversion, exact Java parity

Baseline: optimization R2c `3cd4c4edebdcf3bc031dbede33427eef1882e524`.
The chosen source owner is `AudioBufferConverter.convert` in video processing.
`GeneralAudioInput.decode` calls it on decoded PCM before passing/audio mixing
through `AudioRecoder`. Original Java allocates a direct remixed intermediate
and performs the second direct-buffer allocation for resampling. It often
also runs one relative ShortBuffer get/put loop per output frame. This is a
source-proven repeated data path, not proof of a device-profile hotspot.

## Scope and contract

R3 adds an optional single-call fused direct PCM16 Rust conversion. It avoids
one intermediate direct buffer and redundant full-frame reads/copies. Existing
Java still owns MediaCodec input lifetime, all audio timestamps, decoder
release, output direct buffer, buffer position/limit and fallback. No change
to waveform, music player, video encoder/decoder, networking, account data,
source media, sample rate choice, audio quality policy or timing.

- Only complete 1/2/6-channel input frames and 1/2-channel output, direct
  `ShortBuffer`, positive rates up to 384 kHz, max 1,048,576 shorts per input,
  remixed length or reserved output. Both native and opposite byte orders
  accepted with an explicit swap. Unaligned, heap, oversized, incomplete or
  unsupported inputs use the exact prior Java code. No validation side effects
  occur before fallback. Original Java direct output capacity (including the
  extra ten shorts), position, limit, source position/mark and unused zero tail
  remain intact. C JNI validates actual element capacities, alignment and
  read-only output; Rust rejects overlap and unrepresentable ranges before
  borrowing the caller's memory. No pointers or mutable state are retained.
- Java's existing downmix deliberately uses Java signed-32 overflow and
  narrowing casts. Existing down/up resampler stops when either remaining
  count reaches zero, including tiny blocks where no sample is produced.
  These are **preserved**, not silently fixed. Improving resampling quality
  or timing is a separate compatibility change.
- Rust replaces repeated f32 divisions with an incremental exact rational
  difference. For bounded counts (at most 2^20), Java integer-to-f32 conversion
  is exact. Correctly rounded division is monotone in [0,1]. A rational >= is
  sufficient; fractions with exact gap greater than 2^-24 cannot round to the
  same f32 in that interval. Near negative ties compute the original Java f32
  divisions. A compile-time width copy path avoids generic remix branches for
  native-endian unchanged-channel downsampling. No fast-math assumption is
  made by Rust; C wrapper has no PCM floating-point arithmetic.
- The optional `yumi_core_pcm_convert_v1` export extends ABI v1 without changing
  existing symbols or versions. New C JNI checks ABI and symbol availability;
  previous ABI-v1 archives, absent symbols, mismatched ABI and missing JNI
  all fall back. `AudioBufferConverter` default constructor depends only on
  existing `BuildConfig.YUMI_CORE_QA_EXPERIMENT`; ordinary builds remain Java.
  The capability result is cached per converter instance (no global setting),
  and no output allocation happens if the native archive is unavailable.

## Exact executed host validation

`Tools/rust-migration/check_pcm_conversion_r3.sh` builds a snapshot of exact R2
source + this production PCM module and real C JNI as a release Rust fat-LTO
staticlib, prelinks/localizes the aggregate in the existing one-object pattern,
requires the optional native symbol, links old V1/missing/mismatched libraries
independently, and runs the actual R3 `AudioBufferConverter.convert` against
an exact R2 copy (only class/constructor renamed) plus unchanged remix/resample
classes. Separate JVMs use `-Xcheck:jni`. JDK21 compiler/runtime with Java17
source/target flags (host lacks `--release 17` ct.sym), pinned Rust1.99.1,
official OpenJDK JNI headers, host C `-O3`, fixed random seed and adversarial
cases. Actual native capability is required in present mode, never inferred
from parity after silent fallback.

Final tested modes (all exit 0; each uses 2,717 fixture cases, 5,199,445 exact
output shorts including spare capacity, plus source and behavior assertions):

| Mode | Assertions |
|---|---:|
| New actual native present, QA default on | 11,567,950 |
| Exact old R2 ABI v1 archive (PCM missing) | 11,565,233 |
| Absent ABI/archive symbols | 11,565,233 |
| Mismatched ABI, aborting PCM symbol (must not enter) | 11,565,233 |
| No JNI library loaded | 11,565,227 |
| New actual native present, normal default off | 11,567,950 |

Includes 1/2/6 channel combinations, 1–524,288 frames, 8–384 kHz and randomized
sample rates, opposite endianness, read-only input and output rejection, direct
slices and nonzero positions, capacity/mark parity, signed overflow extremes,
partial/heap/unaligned/overlap fallbacks, bounds rejection. Direct present
probe and real public conversion both compared. Four Rust unit tests pass,
including exhaustive small and 1,000,000 randomized rational comparisons
plus targeted nearest integer ties, and exhaustive incremental schedule
checks, as well as output-bound/legacy truncation cases. Tests are source and
host proof, **not actual Android codec playback**.

## Diagnostic host performance (final implementation)

Paired, counterbalanced actual Java baseline / Rust QA entry timings, 150
warmups and 300 samples per workload, 768 MiB heap, allocation and copying
included. Current host also had other build work; timing values are noisy.
Per-thread Java allocations were 384 → 192 bytes for every timed case. Native
direct intermediate removed exactly `frames × output channels × 2` bytes per
call; this is storage avoided, not measured Android PSS or power.

| Frames, input → output | Java median/p95 µs | Rust median/p95 µs | Direct storage avoided |
|---|---:|---:|---:|
| 1,024 stereo 48→48 kHz | 7.464 / 10.149 | 4.469 / 6.873 | 4,096 B |
| 1,024 stereo 48→44.1 kHz | 36.117 / 46.998 | 7.074 / 9.738 | 4,096 B |
| 1,024 mono→stereo 44.1→48 kHz | 30.957 / 114.483 | 11.591 / 15.730 | 4,096 B |
| 1,024 6→mono 48→44.1 kHz, swapped | 7.584 / 70.572 | 5.431 / 7.814 | 2,048 B |
| 4,096 stereo 48→48 kHz | 11.581 / 22.272 | 6.452 / 11.752 | 16,384 B |
| 4,096 stereo 48→44.1 kHz | 21.780 / 39.604 | 10.139 / 12.272 | 16,384 B |
| 4,096 mono→stereo 44.1→48 kHz | 33.973 / 59.100 | 22.422 / 45.214 | 16,384 B |
| 4,096 6→mono 48→44.1 kHz, swapped | 71.304 / 102.241 | 45.114 / 58.669 | 8,192 B |
| 16,384 stereo 48→48 kHz | 394.866 / 487.749 | 192.559 / 256.338 | 65,536 B |
| 16,384 stereo 48→44.1 kHz | 430.293 / 674.959 | 202.177 / 341.297 | 65,536 B |
| 16,384 mono→stereo 44.1→48 kHz | 121.947 / 267.890 | 78.757 / 162.963 | 65,536 B |
| 16,384 6→mono 48→44.1 kHz, swapped | 127.898 / 201.797 | 110.756 / 144.369 | 32,768 B |

All 12 typical block workloads improved in this paired host run; two tiny
1-/128-frame cases were effectively tied within 0.041 µs. No device speed
claim follows. The actual converter is experimental until physical qualification.

## Integration and next gate

Register `pub mod pcm_convert;` in the core, compile
`yumi-core/bridge/pcm_conversion_jni.c` with the existing native CMake sources,
retain `yumi_core_pcm_convert_v1` in the existing `yumi_core_*` prelink/required
symbol gates, and retain the two exact JNI methods with R8 keep. The standalone
header is `yumi-core/include/pcm_conversion_bridge.h`. The current host proof
isolates this independent R3 slice; full aggregate and signed APK are separate
integration gates. Optional `PCM_NDK_ROOT` runs standalone Android shared ELF
links using NDK27.2.12479018 and 16 KiB page alignment; see final receipt below.

Actual instrumentation source `PcmConversionRustInstrumentedTest` compiled
against Android API36 and AndroidX monitor/JUnit; it requires explicit
`-e yumiRustPcm present` or `absent` and directly probes real native presence
before comparing converter buffer semantics. Need run in isolated matching
ARM64 build with `-PyumiCoreExperiment=true`, plus ordinary baseline, real
MediaCodec source/export audio parity, duration/offset/loop correctness, frame
sizes seen in practice, playback and device performance. No claim of Android
runtime, APK acceptance, default native enablement or complete app rewrite.

### Scoped Android ELF receipt

Final run with `PCM_BENCHMARK=false PCM_NDK_ROOT=<pinned android-ndk-r27c>`
completed **exit 0**. All six host JVM modes and four direct Rust tests reran
successfully from source snapshot hashes printed by the runner. The exact
isolated R2+PCM fat-LTO aggregate was cross-built for `aarch64-linux-android`,
`armv7-linux-androideabi`, `i686-linux-android`, `x86_64-linux-android`,
prelinked/localized with the existing one-object strategy, then linked using
the actual PCM C JNI, Android API21 clang, production exports map, `--no-undefined`,
full LTO, and 16 KiB page alignment. Synthetic JNI lifecycle anchor stands
for a real established strong reference in the app's full aggregate.

**12/12 scoped shared ELF links passed** (present/missing/mismatched for each
ABI). Every present archive retained exact global `yumi_core_pcm_convert_v1`
at prelink; every shared library exposed both expected Java JNI methods but
not the internal Rust export; absent modes retained the correct weak undefined
symbols. 40 PT_LOAD segments across all links observed 16 KiB-compatible
layout. Scoped link verification is not full app/native aggregate execution.

Frozen PCM source SHA256:

- Rust `pcm_convert.rs`: `1a3eb93728c6961cead6fa211f6467514a917c7dfbb733d907e647fa0a70f59a`
- C `pcm_conversion_jni.c`: `4d1d8a54fdc751008b6f43a39fd2186b2751a2bb7f5b618206c171f281e519dd`
- C `pcm_conversion_bridge.h`: `94a90248d3fdfe321f0359833892cc361582d3013d85fee52de7a3d7933d278f`
- Java `AudioBufferConverter.java`: `773a0b9225d869f60401d48a694bc8785b421a9afd4482702510e44f4bb8f03f`
- Java `PcmConversionNative.java`: `222a083b0086efca7449ced89348829a0e85fa3942b6cd8caecb719d18f51d3d`
