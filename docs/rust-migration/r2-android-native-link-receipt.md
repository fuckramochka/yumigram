# R2 Android native-link qualification

## Toolchain and exact source

- Rust / Cargo 1.99.1; Android NDK r27c (27.2.12479018), LLVM/LLD 18.0.3.
- Android API 21 for native prebuild qualification; the app's minSdk remains unchanged.
- Pinned seven existing Rust dependency gitlinks are unchanged. The current R2
  native snapshot included the compact lyric wire, music projection index
  reuse, and streaming waveform implementation. Native source SHA-256:
  `lrc.rs ff0bd8ed31a618c1b18081b9bc802ef60f561a5b3de4d1dad97e1652db731ae1`;
  `music_index.rs f86aeef984c8d0c65824cd451380207d8ee5989179a0bef30733e6220afbe484`;
  `waveform.rs eb48fb47d67565360a9d06bdb58a54ba5b43bd4d4a0e3593b413d45f7ed10547`.

## Actual cross-link (isolated optional ABI)

Run `YUMI_LINK_SOURCE_REV=65a46e1 bash Tools/rust-migration/check_android_jni_link.sh`
with the installed pinned NDK and Rust compiler. It rebuilds the exact R2 native bridge and
`yumi-core` in a standalone aggregate using the production release profile and fat LTO.
It also compiles unchanged production JNI C and the production export map,
then links real shared ELF objects on each target.

| ABI | Present | Old archive absent | Incompatible ABI | Min PT_LOAD alignment |
|---|---:|---:|---:|---:|
| arm64-v8a | PASS | PASS | PASS | 16 KiB |
| armeabi-v7a | PASS | PASS | PASS | 16 KiB |
| x86 | PASS | PASS | PASS | 16 KiB |
| x86_64 | PASS | PASS | PASS | 16 KiB |

12 actual ELF links / 40 PT_LOAD segments. Every present/incompatible object has
six optional internal definitions; every absent object has six unresolved
**weak** references, no strong unresolved optional symbol. Each object
contains only the expected JNI public entry points; Rust symbols are not
exported. Correct Android ELF machine/class checked and no TEXTREL.

Receipt summary TSV SHA-256:
`b0a5bd88236a0ddabd88b582d9ac46734d1ac42609d9ea2f3ebc7b9a0fc99d7a`.
After adding the explicit expanded-ABI guard, the exact committed R2 replay
at `65a46e1fd1c2cea567c55216818218cdcc0bd36c` also passed all 12 links.
Its summary SHA-256 is
`86f13f3d8482778735f17388aaa14fa04b2bc686b4b14fb4dd08cb1846d5ce40`.

This standalone test uses a strong synthetic existing API anchor. It is
not a build of all Rust dependencies and does not execute on an Android
device.

## Real full aggregate gate

`Tools/rust-migration/check_android_full_bundle.sh` accepts an ABI,
the original prelinked archive, a candidate full prelinked archive, and
an empty receipt directory. It compares names **and symbol types** of every
legacy C API (including UniFFI metadata and functions), rejects any lost or
changed original symbol and partial optional ABI, and requires exactly the
six versioned Yumi exports to be added when the old archive lacks them.
It then performs real Android NDK JNI links with the original and candidate
archives, using the existing `tlottie_width` API as the strong reference
instead of a synthetic anchor. The exact old archive missing the six symbols
is rejected when incorrectly supplied as the new candidate.

The production prebuild optionally accepts
`YUMI_RUST_TOOLCHAIN_ROOT=/absolute/path` for an already-installed official
standalone Rust distribution. Both rustc and Cargo must match the exact
pinned version, compiler sysroot must resolve to that distribution, and the
required target std libraries must exist. The rustup path remains the
default. Tests rejected both an absent standalone compiler and a different
resolved sysroot. This supports offline reproducible compilation without
changing toolchain versions.

The expanded gate reads explicit grouped Rust and JNI export manifests. A
previous archive may contain a complete group or omit it entirely; partial
groups, changed prior types, missing original names and unlisted new names
are rejected. The synthetic extension test added two reviewed test-only
symbols (one real JNI fixture source, one address-only non-JNI fixture),
linked against both an older 654-symbol and a prior 660-symbol archive, and
rejected a deliberately partial group. This validates the extensible gate,
not actual new application features.

The earlier R1 ARM64 full aggregate recompiled in 2m54s, produced a 13,680,958
byte archive (SHA-256
`7e06f74fc57e01612ae95ec0e2283189c643ea17b232256a1c58c7eb93823caa`),
and passed preservation of all 654 original names and types, addition of
exactly six optional symbols, and both real full-archive JNI ELF links.

R2 exposed a real build-provenance bug during an attempted incremental
rebuild: copying an exact source snapshot with older preserved mtimes
caused Cargo to reuse the R1 archive (0.51-second build, identical bytes).
That result was discarded, not counted as a new build. The prebuild now
computes a content digest over local Rust crate and bridge inputs and
invalidates only the local `yumi-core` and aggregate `tgrust` packages on
an absent/changed receipt. The exact R2 ARM64 rebuild removed 15 stale local
package files (37.8 MiB), explicitly recompiled both crates in 1m07s, and
produced a new 13,682,030 byte aggregate, SHA-256
`84932a2409c6042d7219d3c923ad4f44d8b6ba033bb9024f7543c11af25a4315`.
The full old/new archive symbol and Android JNI cross-link gate passed:
654/654 original names and types preserved, six new exports, eight PT_LOAD
segments aligned to 16 KiB and only five intended JNI fixture entry points.
The candidate and baseline shared ELF SHA-256 values respectively:
`1ef181bf0e9ef19e77c3e20e3b90ca32c678d585cc5e18672e4d6563c2f18697`,
`9d29a327fff3dceb1e7ee2f7a33e8c94ed6fc5a98b77f9baa0c3d902c3a98abb`.

The full aggregate gate does not replace the signed app, real-device
acceptance, or feature/performance gates. Ordinary builds keep the previous
owners until the explicit qualification gates are satisfied.
