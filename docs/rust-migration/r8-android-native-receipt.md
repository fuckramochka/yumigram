# R8 Android Rust aggregate qualification

## Immutable input and preflight

- Exact source commit `8990bf2b29f1f0ce61362de1a0e41632ed54147d`;
  tree `38a7740970e5c8f6d95339c10d8d041a68595d42`.
- Native source inputs extracted from that commit and independently hashed:
  source manifest SHA-256
  `092586bc78c2fe526381ae41ee2c3db8902ffe0ab229a03dac554ba34f851461`.
- Original seven Rust Git pins and four baseline archive blob identities
  matched; dependency trees clean; no tracked prebuilt binary changed.
- Rust/Cargo 1.99.1, Android NDK r27c (27.2.12479018), native API 21.
- Explicit ABI manifest: 23 optional names (previous 21 plus RGBA multiply
  and voice-particle triplet sort).
- JNI manifest: 14 real Java methods across 12 C source files; six non-JNI
  C/C++ owner symbols receive explicit address-only weak fixture probes.
- All twelve actual C JNI sources compiled on all four NDK target
  architectures with production-style LTO and `-Wall -Wextra -Werror`:
  48/48 checks passed. Summary SHA-256
  `1ff9fc4fe2b465c5108561b16e63a8f8083b0a70d55cc65106c587e966b3b0bb`.

Full immutable-source aggregate builds reuse the previously qualified pinned
dependency cache and invalidate the two local packages on a changed exact
source/raw archive marker. The full gate compares each target against both
the original checked-in bundle and the exact verified R7 aggregate. Cross-link
evidence is not full Android application execution or a device-performance
claim.

## Exact R8 ARM64 actual aggregate

The full production aggregate produced a 13,791,052-byte final output:
`4eaf06da5a55cdb25ea0803e49910e95037ea8d2f790db9495732ff622e085cb`.

| Baseline | Prior API names/types preserved | Exact newly added functions | Old/candidate links |
|---|---:|---:|---|
| Original checked-in ARM64 archive | 654/654 | 23 | PASS/PASS |
| Verified R7 ARM64 aggregate | 675/675 | 2 | PASS/PASS |

Four actual AArch64 ELF64 JNI shared links passed with sixteen PT_LOAD
segments aligned to 16 KiB, seventeen intended JNI entries, approved Android
system dependencies and no TEXTREL. R8 localizes all 23 optional functions,
R7 localizes 21 and leaves precisely two weak absent, and the original bundle
leaves all 23 weak absent.

- Exact local source digest:
  `aa0470b84a89afe7baee3c651b663422ca64c708ccd93b40c78a0b0cb2bec2d8`.
- Raw Cargo archive digest, independently checked against marker:
  `f805d07c73629013e647705cc463aabcd74e9a354763755eca777fe28fa96cb2`.

## Exact R8 all-architecture result

Every architecture: original preserved=654 added=23 removed=0 type_changes=0; previous preserved=675 added=2 removed=0 type_changes=0.
Actual successful JNI ELF links: 16; PT_LOAD segments: 63, all 16KiB aligned.
Source digest: aa0470b84a89afe7baee3c651b663422ca64c708ccd93b40c78a0b0cb2bec2d8
| ABI | Final aggregate bytes | SHA-256 |
|---|---:|---|
| arm64-v8a | 13,791,052 | `4eaf06da5a55cdb25ea0803e49910e95037ea8d2f790db9495732ff622e085cb` |
| armeabi-v7a | 11,671,920 | `515c8750fea3be70c29c52eaefa1a5627b72976749b72ef0927644eab9a9495a` |
| x86 | 11,644,612 | `1989dc508e94bb0974af6dfdf1b9fa9852178730471369ec0a3f12e55a93eb39` |
| x86_64 | 13,920,004 | `d2597ebb083f416bc6c73e60d9ef32d06b19d1e5d5b74c1f69360e224377d580` |

All sixteen shared fixtures had seventeen intended JNI entries, expected weak/local visibility, allowed Android dependencies and no TEXTREL. The immutable source manifest was rechecked after building. No tracked prebuilt binary changed.
