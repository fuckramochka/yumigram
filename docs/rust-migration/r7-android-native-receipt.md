# R7 Android Rust aggregate qualification

## Immutable input and preflight

- Exact source commit `75bb56cc681f09422ac1457cfc654a905cad5814`;
  tree `90ada790a833ddbbeb1ec4b9576010aa2c4c46ba`.
- Source-file manifest for native files extracted from that exact commit:
  SHA-256 `81c27a6183f86799c2edab548879d17ce9ae02de30329a20134a0896b3d546cc`.
- Original seven dependency Git pins and four checked-in baseline archive
  blobs all matched the exact commit. Dependency trees remained clean.
- Rust/Cargo 1.99.1; Android NDK r27c (27.2.12479018), native API21.
- Explicit ABI manifest: twenty-one optional functions (previous twenty
  plus `yumi_core_alpha_invert_v1`).
- JNI manifest remains thirteen real Java entry points across eleven C
  bridge files; five non-JNI C/C++ symbols use explicit weak-address
  fixture probes only, not fabricated execution.
- All eleven actual JNI C files compiled for all four NDK target architectures
  with production-style visibility/LTO and `-Wall -Wextra -Werror`: 44/44
  checks passed. Summary SHA-256
  `2e2c58d3ced83d19d1f9b7fb05074d3c2ac59c29fdd3d3a1740a9c927730c400`.

Full aggregate qualification uses the pinned dependency cache and exact
source/raw archive hash invalidation; the checks compare against both the
unchanged original archive and the previous verified R6 archive. All earlier
wave artifacts remain separate. These checks do not constitute a complete app
build, hardware execution or a performance measurement.

## Exact R7 ARM64 actual aggregate

The warm pinned full aggregate produced a 13,777,968-byte final archive:
`319e217f374dd537480c8e736440b4898835c46cffd60063f03050379ccd7613`.

| Baseline | Prior API names/types preserved | Exact newly added functions | Old/candidate links |
|---|---:|---:|---|
| Original checked-in ARM64 archive | 654/654 | 21 | PASS/PASS |
| Verified R6 ARM64 aggregate | 674/674 | 1 | PASS/PASS |

Four actual AArch64 ELF64 JNI links passed, with sixteen PT_LOAD segments
aligned to 16 KiB, sixteen intended JNI entries, approved Android system
dependencies and no TEXTREL. R7 localizes all twenty-one optional functions;
R6 localizes twenty and has exactly one weak absent; the original archive
has all twenty-one weak absent.

- Exact local source digest:
  `189dc658e7df52dcf64eb3b73cbc6e83ff46af2c75ca089a54789102a0706f9b`.
- Raw Cargo archive digest, independently checked against marker:
  `3086b81c4fa488485389e1c0aeb3cd07c5c3f21d0d7cd5c4e0d355cdafebc259`.

## Exact R7 all-architecture result

Every architecture: original preserved=654 added=21 removed=0 type_changes=0; previous preserved=674 added=1 removed=0 type_changes=0.
Actual successful JNI ELF links: 16; PT_LOAD segments: 63, all 16KiB aligned.
Source digest: 189dc658e7df52dcf64eb3b73cbc6e83ff46af2c75ca089a54789102a0706f9b
| ABI | Final aggregate bytes | SHA-256 |
|---|---:|---|
| arm64-v8a | 13,777,968 | `319e217f374dd537480c8e736440b4898835c46cffd60063f03050379ccd7613` |
| armeabi-v7a | 11,660,132 | `caa2b5e4bd19d5a451e7cfe453c5e21179bf979f823c3cf387330f6e127ad4f0` |
| x86 | 11,629,452 | `0c51d2b88034929e50a6c7c086ab8912d1a06ceabf9eff627a7d8c5292165c07` |
| x86_64 | 13,905,560 | `2781bbff8b572b0bb8800cc8ab75b7107381ab053a495ec63cbce21644c2f899` |

All sixteen shared fixtures had sixteen intended JNI entries, expected weak/local visibility, allowed Android dependencies, and no TEXTREL. Exact frozen source files rechecked after all builds. No tracked prebuilt binary changed.
