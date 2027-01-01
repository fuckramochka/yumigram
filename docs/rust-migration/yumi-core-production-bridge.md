# Optional production Yumi core bridge (ABI v1)

## Scope and defaults

The Android production sources are connected to the existing bundled Rust
archive, not a second Rust runtime. The only new dependency of the tgrust
workspace is local, dependency-free yumi-core v0.1.0. Existing registry
versions/sources/checksums and all original C APIs stay unchanged. The current
set is deliberately bounded: lyric parsing, music-library row projection and
streaming waveform accumulation/packing. The Java music projection worker is
an independent prerequisite and remains the original Java UI owner.

Ordinary builds omit the Gradle property or use a value other than the exact
string true. They generate BuildConfig.YUMI_CORE_QA_EXPERIMENT=false and pass
YUMI_CORE_WAVEFORM_EXPERIMENT=OFF to CMake. They retain legacy Java/C behavior.
The isolated candidate build explicitly sets -PyumiCoreExperiment=true once:
the Java owners may use the candidate and the native waveform option becomes
ON. No user-facing setting, ordinary release enablement, database/storage
migration, change to account identities, networking, codec replacement or
plugin bridge is part of this slice. Do not distribute/enable the qualification
build as an ordinary release without the device acceptance gate.

## How to qualify an Android build (not performed in the host receipt)

1. Use the complete optimization checkout at the intended revision, with all
   original submodule pins initialized and the pinned Rust toolchain and NDK
   from rust-bundle/rust-toolchain.toml and app build.gradle. Do not modify
   signing files, release workflow or other branches. For the test ABI, rebuild
   the existing aggregate archive with the established script, for example:

       cd TMessagesProj/jni/prebuild
       ABIS="arm64-v8a" ./build_rust_bundle.sh

   The script now verifies all six ABI v1 symbols after the same existing
   whole-archive prelink and symbol localization, before replacing that ABI's
   archive, and records yumi-core and yumi-core-abi=1 alongside the original
   dependency provenance. Record exact archive hash and revision, not just the
   marker. The older archive remains valid: new optional references are weak
   and the app falls back transparently if the version or any required symbol
   is missing. No new prebuilt binary is checked in by this change.

2. Build the same isolated debug/test variant used by your baseline Android
   harness, adding -PyumiCoreExperiment=true to its normal Gradle command.
   For separate worker-only A/B capture in an isolated test account, set the
   existing MusicLibraryController prefs boolean rust_music_projection_worker
   to true and rust_music_projection_native to false, then reopen the dialog.
   To test the explicit native path in a qualification build, keep both true
   (their candidate defaults); both flags are ignored in ordinary builds,
   even if retained QA preferences say true. Native is also ignored for synchronous UI. A worker rejection always uses the Java fallback.
   The lyric repository/import owners use the BuildConfig flag explicitly per
   parse, without changing a process-global runtime property.
   Do not change package ID, signing, ABI, app data or baseline features.
   Compare against the exact same source and variant without that property
   (default legacy), on the same device and synthetic content. The CMake
   switch is also exposed as -DYUMI_CORE_WAVEFORM_EXPERIMENT=ON in direct CMake
   qualification builds. Turning on a flag alone does not prove the linked
   backend exists; require a rebuilt archive plus device/native-selection
   receipts demonstrating the candidate actually ran.

3. Run the instrumented owner tests with synthetic inputs and real Android
   runtime ownership, plus the existing media/UI/plugin/data regression gates.
   Require identical output and current-account/latest-generation behavior.
   Record APK SHA, signature, ABI, Android version and real measurements
   before claiming speedup. Disable experiment flags if any gate fails.

## ABI and resource contract

- Rust owns only invocation-local compute. C JNI checks ABI v1 and function
  availability independently per operation. Missing/incompatible versions or
  symbols return null to the Java legacy path, without a load failure. Existing
  tgrust prelink produces one aggregate object already strongly referenced by
  old library APIs, so optional weak references resolve when included. The app
  JNI export script hides Rust/C internals, exposing only existing Java_* and
  lifecycle entry points. Two exact R8 keeps retain the new static JNI names.
- LRC: bounded UTF-8 input at most 256 KiB, output at most 4 MiB, LRC2 (LRC1 from previous archives; decoder accepts both)
  little-endian record wire; one Rust allocation transferred to C JNI, copied
  into Java-owned bytes, and freed exactly once via the matching Rust allocator
  with the returned length. Java owns the strict decoder, including repeated
  lines and UTF-16 indices. Malformed strings/wire and unavailable bridge use
  the existing parser.
- Music: at most 100,000 rows, 4 Mi UTF-16 units per corpus, 16 Ki UTF-16 units
  per query; Java supplies normalization/order/group IDs, and Rust emits bounded
  row-index/count pairs. No Java object, handle, callbacks or global per-account
  state passes through JNI. Java retains original adapter identity, readiness
  callback ordering, and the actual worker/UI owners.
- Waveform: native C checks ABI and both entry points before choosing the Rust
  path for a single Opus decode. State is caller-owned and pointer-free. The
  same PCM chunks reach native kernels; C retains actual legacy normalization
  arithmetic and decoding. The experimental path cannot publish partial output
  if a kernel reports an invalid state.

## Native host gate and limits

From the complete checkout on Linux with the pinned compiler, a real JDK
17+ (including JNI headers), binutils and a C compiler:

    bash Tools/rust-migration/check_yumi_core_jni.sh

Set JAVAC, JAVA, JNI_INCLUDE_ROOT and JNI_INCLUDE_PLATFORM explicitly if the
JDK tools and actual JNI headers live apart. The script creates a temporary
scratch staticlib using the exact production ABI module and local yumi-core,
prelinks/localizes the aggregate object, forces normal archive extraction
through a strong placeholder for an existing export, links the exact production
JNI C code, then tests present, absent, and incompatible ABI archives in
independent JVM processes with -Xcheck:jni. Version mismatch uses aborting
counterpart functions, so attempting to call them fails the test. The ordinary
Android export script is used to check public JNI visibility. Direct C tests
exercise output ownership, valid allocations, rejected input/capacity and empty
projections. The production Java owners are compared with their existing
legacy paths; native-present tests require actual non-null native results.

Host proof recorded with Rust/Cargo 1.99.1 and OpenJDK 21 runtime + official
OpenJDK 21 JNI headers. The host aggregate reproduced all six symbols and
linked all three modes with --no-undefined. The isolated exact ABI module
also built as fat-LTO staticlibs with pinned Rust std for all four existing
Android targets; symbol receipts showed all six code exports each.
This does **not** build the entire tgrust dependency closure, the real
Android C/C++ links, R8/Gradle application, decoder runtime or signed APK.
The local workspace has no complete pinned NDK/submodule/Android build and
no physical Android measurement. Do not mark release acceptance from this
host proof or use it as device-latency evidence.

The LRC2 schema, exact R1/R2 compatibility matrix and paired host receipt are
in [D08 R2](d08-lrc-r2-receipt.md). Require instrumented argument
`-e yumiRustLrcWire 2` for a new archive, in addition to `-e yumiRustLrc present`.
