# R6 Android Rust aggregate qualification

## Immutable input and preflight

- Exact source commit `ad4a8c88a00e43eeee3b17b7ba2b8a6b2fedc365`;
  tree `32a8a262910337012794fa2eefac391eef4bdd27`.
- Native source files extracted from the exact commit; source-file SHA-256
  manifest digest
  `c1d850cc574611c6fb616ca7f9060a671370584fb95fb4fb434ef9cb84b3f1f8`.
- All seven original dependency Git pins and four baseline archive blob
  identities verified. Dependency working trees are clean. No tracked
  prebuilt binary was changed.
- Rust/Cargo 1.99.1; Android NDK r27c (27.2.12479018), native API 21.
- Explicit ABI manifest: twenty optional function names (previous seventeen
  plus image alpha extraction, ID3 unsynchronization, sticker boundary).
- JNI manifest: thirteen production JNI methods across eleven C files;
  four non-JNI C/C++ owner symbols have explicit address-only fixture
  references, not simulated runtime calls.
- All eleven actual JNI C files compiled on all four NDK targets using
  production-style LTO/visibility flags and `-Wall -Wextra -Werror`:
  44/44 checks passed. Summary SHA-256
  `2e2c58d3ced83d19d1f9b7fb05074d3c2ac59c29fdd3d3a1740a9c927730c400`.

The full pinned aggregates are built in the preceding verified dependency
cache. Exact content and raw Cargo archive hash markers invalidate both local
packages when a frozen wave changes. The full gate compares against both the
original checked-in archive and the previous exact R5 aggregate. All previous
qualification artifacts remain separate. ELF cross-link evidence is not a
complete Android application/device test or performance claim.

## Exact R6 ARM64 result

The actual warm full aggregate rebuilt both local packages in 1m03s and
produced a 13,767,346-byte output:
`5c460ab15f1d684ba2725d5c24e59c275c3d686edf1ce746822dc960c34256e7`.

| Baseline | Prior API names/types preserved | Exact newly added functions | Old/candidate links |
|---|---:|---:|---|
| Original checked-in ARM64 archive | 654/654 | 20 | PASS/PASS |
| Verified R5 ARM64 aggregate | 671/671 | 3 | PASS/PASS |

Four actual AArch64 ELF64 JNI links passed, with 16 total PT_LOAD
segments aligned to 16 KiB, permitted Android dynamic dependencies and no
TEXTREL. Each shared fixture has sixteen intended JNI public entries
(thirteen production methods and three fixture entries). R6 localizes
all twenty functions, R5 localizes seventeen and leaves three weak absent,
and the original archive leaves all twenty weak absent.

- Exact local source digest:
  `5c4c1d3ebd501261e9774d9bf1d276de091a75ab48ff22f5786d73d64320c92a`.
- Raw Cargo archive digest, independently checked against per-target marker:
  `82362357fd1f02960f2fd64335227cdd53af94fe74bd8d3bc5ee54b9c86cd8f9`.

## Exact R6 all-architecture result

Every architecture: original preserved=654 added=20 removed=0 type_changes=0; previous preserved=671 added=3 removed=0 type_changes=0.
Actual successful JNI ELF links: 16; PT_LOAD segments: 63, all 16KiB aligned.
Source digest: 5c4c1d3ebd501261e9774d9bf1d276de091a75ab48ff22f5786d73d64320c92a
| ABI | Final aggregate bytes | SHA-256 |
|---|---:|---|
| arm64-v8a | 13,767,346 | `5c460ab15f1d684ba2725d5c24e59c275c3d686edf1ce746822dc960c34256e7` |
| armeabi-v7a | 11,659,838 | `1589005974bf6d61ed65424f26170273d89c308b27fd1aaec2493381413fe119` |
| x86 | 11,618,058 | `368a3cf31638d9cc873e23300f2c92614b54d60f9e75b5d837f5d4f4fdc4e4f1` |
| x86_64 | 13,890,394 | `4cf2ab1ada95304f7b034192f169481307f927ed8cde0b1dbf421ad73961af8a` |

All 16 shared fixtures had sixteen intended JNI entries, correct weak/local visibility, allowed Android dependencies, and no TEXTREL. The frozen source manifest rechecked after all builds. No tracked prebuilt binary changed.
