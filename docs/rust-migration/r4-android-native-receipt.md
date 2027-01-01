# R4 Android Rust aggregate qualification

## Immutable input and native preflight

- Exact source commit `fd01ec35bdfa83b5cd99db9c909168a7161e1b3d`;
  tree `bc069daccb62f0772f28898a82e2a30f6bfa9441`.
- Source files extracted from that commit; manifest SHA-256
  `6895294301008425ad3d60b3d12bf7c097292c4ff6b6b628355aeae2b8247b89`.
  No uncommitted R5 source was copied.
- Seven existing Rust dependencies and all four original checked-in aggregate
  blobs matched the exact Git pin/blob IDs, with clean dependency trees.
- Rust/Cargo 1.99.1, pinned NDK r27c (27.2.12479018), native prebuild API21.
- Explicit ABI manifest: 13 optional names (the previous ten plus Yumior contour
  batch, text style runs, and image CDT histogram).
- JNI manifest: eight production JNI methods across six C bridge files.
  Image invert and CDT histogram are non-JNI C++ owners; the isolated full
  link fixture has explicit address-only weak references for both, not runtime
  calls.
- All six real JNI C sources compiled with production-style LTO and
  `-Wall -Wextra -Werror` on each of the four Android target architectures
  (24/24). Summary SHA-256
  `a7a552d9d61b724c8519ebce5dc0167f09c40b96eac5c19bbb67529172894cdb`.

Full aggregate builds use the previous pinned dependency cache, but content/raw
archive marker mismatch explicitly invalidates the local kernel and aggregate
packages. All previously qualified archives and exact source snapshots remain
separate. The original checked-in binaries are not changed. A successful native
link is not a complete Android application build, hardware test, or performance
measurement.

## Exact R4 ARM64 actual aggregate

The warm full pinned aggregate explicitly recompiled both local kernel
packages (1m09s Cargo) and produced a 13,731,816-byte final archive:
`9520ed736c3438ab454a49762ab094753ec7f46db93c9c93fab20687a626634c`.

| Baseline | Prior API names/types preserved | Exact newly added functions | Old/candidate links |
|---|---:|---:|---|
| Original checked-in ARM64 archive | 654/654 | 13 | PASS/PASS |
| Verified R3 warm ARM64 aggregate | 664/664 | 3 | PASS/PASS |

Four actual AArch64 ELF64 JNI fixture links passed (16 PT_LOAD segments,
all 16 KiB aligned). Each exposes eleven intended JNI entry points (eight
real methods and three explicit fixture entries), with permitted Android
dynamic dependencies and no TEXTREL. R4 localizes all thirteen optional
symbols; the original archive leaves all thirteen weak absent; R3 localizes
ten and leaves exactly the three new functions weak absent.

Per-target source/raw archive hash marker:

- Source digest
  `aad2abd76a06680875e231e721a73ff31e9fc1c8c627e06b6055ccfcc18b1c12`.
- Raw Cargo digest
  `dd57a5a6e22b8a027ad707648bef8a43b9d2c6b0929917559219ef037070288a`.

## Exact R4 all-architecture result

All four pinned full aggregate builds and their old/R3 baseline comparisons
completed. Each candidate preserved the 654 original API names/types and
added exactly 13 optional symbols; the R3 comparison preserved 664 names/types
and added exactly 3. All 16 actual JNI ELF links passed (63 PT_LOAD segments,
all 16 KiB aligned), with eleven intended JNI entries per ELF and correct
weak/local visibility. All four source provenance records used the same
R4 source-content digest shown above.

| ABI | Final aggregate bytes | SHA-256 |
|---|---:|---|
| arm64-v8a | 13,731,816 | `9520ed736c3438ab454a49762ab094753ec7f46db93c9c93fab20687a626634c` |
| armeabi-v7a | 11,630,336 | `b24723633a2f176ecb724a025d3db61e66313f914b3f425c224b2d904ab6ca44` |
| x86 | 11,579,640 | `6b6fe672e172a45a7ddf4d5ff20fe05aa36c3c17f2d0acfbd5fe6052deb35f21` |
| x86_64 | 13,850,832 | `c134b909f53c87685aff1e3f344208c87517dfd9efe2ad33c96d6db719bff599` |

The exact frozen R4 source files were rechecked after building. No tracked
prebuilt binary was changed and no on-device performance claim is implied.
