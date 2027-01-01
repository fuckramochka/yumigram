# R5 Android Rust aggregate qualification

## Immutable input and preflight

- Exact source commit `20d59be626557ee2f88ea21483bc3627b9c5be02`;
  tree `b45a67e38b49d070ab3c33305f252786ae4761b0`.
- Local native source files extracted from that commit, not an active working
  tree. Source-file SHA-256 manifest digest
  `745ca67138cc3e7a6bc2a49f72d1fbe8a54bcc7e732379506ce32f02f9410c2b`.
- Original seven dependency Git pins matched clean source trees, and the four
  old aggregate archive blob IDs matched the exact commit.
- Rust/Cargo 1.99.1, Android NDK r27c (27.2.12479018), API 21.
- Explicit manifest: 17 ABI function names (previous thirteen, plus Round
  inset projection, SVG path, RGBA region sums, and dialog sorting).
- JNI manifest: 11 actual JNI entries across nine C source files. Three
  non-JNI image-owner symbols receive explicit address-only weak fixture
  references in the full-bundle link gate. They are not invoked by the fixture.
- All nine real JNI C sources compiled on each of the four Android
  architectures with production-style LTO/visibility and
  `-Wall -Wextra -Werror` (36/36); summary SHA-256
  `5db0c32a6ce46698bee8cdade0dd2e1087be6557caeb80780cffddcb4e03df88`.

The full aggregate rebuild preserves the pinned dependency cache, invalidating
both local packages when the exact input/raw archive receipt changes. Full
link qualification compares the unchanged original archive and the immediately
previous verified R4 aggregate, including exact old symbol names/types, new
manifest, actual JNI C sources, weak fallback and 16 KiB alignment. No new
archive is committed to the tracked prebuilt tree.

This is native archive and ELF-link qualification, not real Android hardware
execution or performance measurement.

## Exact R5 ARM64 result

The pinned full aggregate rebuilt both local packages in 1m01s and emitted a
13,758,246-byte archive:
`f35a95eecd5cf59328831b7168777ccda5005fb060f08a21351c21946bf121bd`.

| Baseline | Prior API names/types preserved | Exact newly added functions | Old/candidate links |
|---|---:|---:|---|
| Original checked-in ARM64 archive | 654/654 | 17 | PASS/PASS |
| Verified R4 ARM64 aggregate | 667/667 | 4 | PASS/PASS |

Four AArch64 ELF64 links passed (16 PT_LOAD segments, all 16 KiB aligned).
Each contains exactly fourteen intended JNI entry points (eleven production
methods and three fixture entries). R5 localizes all seventeen optional
functions; R4 links thirteen and leaves exactly the four new symbols weak
absent, while the original archive leaves all seventeen weak absent.
Approved Android dynamic dependencies and absence of TEXTREL were verified.

- Exact source-content digest:
  `bc022cfd686b8a53abe3ed554341c7a1df19e3e2c5e9d88d8b2098de383e02ce`.
- Raw Cargo archive digest:
  `6e134381e09c336b713bef57bda270139cbf3b7698c1998b932e7530994fd5a9`.

## Exact R5 all-architecture result

Every Android ABI completed the actual full aggregate and both baseline
comparisons: 654 original names/types preserved plus exactly 17 optional
functions, and 667 R4 names/types preserved plus exactly four. All 16 real
old/candidate ELF links passed (63 PT_LOAD segments, all 16 KiB aligned,
14 intended JNI entries, expected weak/local symbol visibility). The four
provenance records agree on the R5 source-content digest above.

| ABI | Final aggregate bytes | SHA-256 |
|---|---:|---|
| arm64-v8a | 13,758,246 | `f35a95eecd5cf59328831b7168777ccda5005fb060f08a21351c21946bf121bd` |
| armeabi-v7a | 11,654,270 | `94c2f52f18a814b6e6ee5e0e6454a18c7c86df043de1b67f837d72c3ebb22bed` |
| x86 | 11,606,062 | `8a18293e940b9fcce1a24324031453c602544f78b021b0aa0a838fedc5cec5e7` |
| x86_64 | 13,879,542 | `6237a0adb33518d9a8c0b09613360db4b1b80db07320514ebfd9605e40cc7d99` |

The immutable source manifest was rechecked after the build; no R5 archive
was committed to the tracked prebuilt tree.
