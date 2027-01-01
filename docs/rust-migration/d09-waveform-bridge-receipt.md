# D09 waveform batch candidate and optional native route

Baseline optimization source: `95edd4fe34b30ccc1e70583fba4dc9f607b48f76`.
The production entry is `MediaController_getWaveform` in `jni/audio.c`; the same
entry is used by the recorder's native getWaveform. The original Opus open,
reported duration, op_read counts, failure behavior, and JNI result ownership
remain C-owned. No whole-file PCM allocation, extra decoding pass, JNI per
sample, Java callback, or changed downstream UI/state. The candidate processes
the exact legacy loop count (op_read returns samples per channel; no implicit
stereo multiplication/downmix). Raw fixture tests therefore prove the legacy
arithmetic *conditional on the same decoder output*, not independent Opus
decoder output equivalence.

The new `YUMI_CORE_WAVEFORM_EXPERIMENT` CMake option is OFF by default. The
experimental C route requires exact ABI v1 plus both optional native exports
before starting a decode; a missing/old/mismatched bundle selects the original
C path. A deliberately rebuilt tgrust archive plus explicitly enabled candidate
flag is required. A Rust call failure after admission discards the waveform, never
publishes partial data or switches implementation inside an invocation. The
candidate PCM buffer is invocation-owned; the unchanged legacy route retains
its existing buffer policy. The ABI state is zero-initialized, fixed 216 bytes,
contains only values, and admits up to 65536 samples per synchronous chunk.
Rust accumulates contiguous peak intervals rather than dividing on every sample.
C keeps the legacy 100-bucket float normalization, because host
`-ffast-math` can produce differing integer conversion near boundaries:
an exhaustive arithmetic-only comparison found 3612 valid sums above the
normalization floor where fast-math and strict operations differed. Rust
receives the already computed peak and performs integer clamping/packing.

## Reproducible host proof

```sh
python Tools/rust-migration/check_waveform_bridge.py
cargo test --offline --locked --manifest-path TMessagesProj/jni/yumi-core/Cargo.toml
cargo build --offline --locked --target aarch64-linux-android --lib --manifest-path TMessagesProj/jni/yumi-core/Cargo.toml
```

The Python check extracts the actual baseline/current waveform JNI method and
packing helper from the specified commit and worktree respectively, compiles
the C bodies with the native target fast-math/unroll/no-alias flags, then links
the actual Rust module into a host executable. Synthetic JNI and decoder
provide deterministic PCM chunks, not a real Opus decode. The old and new
archive modes, mismatched version, signed extremes, silent and constant
vectors, 100-value/63-byte exact comparisons, chunk sizes 1..65536, short
and long/negative-reported lengths, normalization boundaries, decoder errors,
open/allocation/JNI failures, invalid ABI arguments and index wrap are covered.
Host run: 7,974 fixture calls per default/old-bundle fallback and 7,975 for
new-bundle candidate (includes version-mismatch invocation), all pass.

## Gates NOT RUN

No full Android CMake/Gradle/native archive rebuild, actual decoder fixture,
physical device, cross-ABI JNI/link receipt, or measured device CPU/battery
improvement. Pure aarch64 Rust library compilation is not Android linking.
Keep this option disabled by default until independent device A/B, actual
Opus decode/control and error/ownership smoke receipts pass. Existing
geometry and byte-range calculations are not wired through per-frame or
per-read JNI: their tiny cost and unresolved whole-solver/IO semantic gates
make that both unnecessary and risky. Their pure candidates remain available.

## Additional isolated candidates

```sh
python Tools/rust-migration/check_geometry_range_oracle.py
```

The host oracle compiles the actual baseline ProfileGiftOrbit Java class with
a narrow unused music-pulse stub and reflects its private ring projection;
base angle and stream budgets are extracted from exact source. Compared to
actual Rust modules: 4,096 stateless geometry cases passed (base-angle float
bits exact, ring-point maximum absolute error 5.68e-14 dp, extents within float
printing tolerance); 700 stream-budget/read-decision cases passed, of which
175 over-transfer cases preserve EOF but clamp negative Java internal budget
to zero. These are not full dynamics, phase/settling, availability/IO, or
device parity. Tiny arithmetic remains pure/unwired until a meaningful
batched boundary and the remaining gates are justified.
