# R3 Android Rust aggregate qualification

## Immutable input

- Qualification source commit:
  `f0cdca9b331b3e0e1f5019dd2072761e5c8476c1`
- Source tree:
  `3f26e3d1aea05162dc3fcff6beddefd2b177f5b9`
- Rust/Cargo 1.99.1; Android NDK r27c (27.2.12479018), API 21.
- All original dependency gitlinks verified at the exact commit with clean
  dependency source trees; no dependency update.
- Original four checked-in `libtgrust.a` archives verified against the exact
  Git blob IDs from that commit. They are not modified or replaced in Git.
- Local candidate inputs were extracted from the exact commit, not copied
  from an active R4 working tree. The production prebuild and full gate from
  that commit are used.
  Source file SHA-256 manifest digest:
  `4c5d22577cad77cb021065008012c6e1de5945f2f79233a14182ae39a6bc02b6`.

The Rust manifest specifies the immutable six ABI v1 symbols plus four
single-function capability groups: artwork blur, emoji parser, PCM conversion,
image-invert statistics. The JNI manifest specifies six real Java JNI methods
in four C source files; image invert is a non-JNI C++ owner and receives an
explicit address-only link fixture reference, not a fabricated call.

The cross-architecture C preflight successfully compiled all four actual JNI
sources for all four NDK targets with production-style LTO/visibility flags and
`-Wall -Wextra -Werror` (16/16 compilation checks). This is not application
execution. The exact committed snapshot was rechecked; compilation summary
SHA-256 `84d6f0c58fce46c8273d6bd961155c1928c40ed10cecb2bd978f780f495efb2b`.

## Qualification method

1. Build the actual full Rust dependency closure, including the new local
   kernels, with the production prebuild. Cargo is locked; the toolchain and
   Android target components are pinned. A per-target source-content/actual
   Cargo archive SHA receipt invalidates the two local kernel packages if a
   restored cache is inconsistent, even with older preserved source mtimes.
2. Compare all old external API names and symbol types. New names must exactly
   match the complete manifest and be normal function definitions.
3. Link all manifest production JNI sources against the original and candidate
   full archives with actual Android NDK tools, using a real prior tlottie API
   strong reference and only explicit fixture lifecycle/non-JNI probes. Verify
   JNI export visibility, weak-absent versus hidden-present optional symbols,
   ELF machine/class, approved Android dynamic dependencies, no TEXTREL and
   16 KiB PT_LOAD alignment.

This is actual archive compilation and actual native cross-linking, not full
libtmessages C++/Android runtime or signed APK testing. No performance
improvement number is inferred from a linker receipt.

## Exact R3 ARM64 result

The full pinned aggregate compiled successfully from the immutable R3 source
snapshot in 3m49s, including all existing Rust libraries. Final archive:
13,713,998 bytes, SHA-256
`6880daf5f3c611e8880703e4d45548635b7c0d1191f61f4caa5bb284d2d82249`.

| Baseline | Prior API names/types preserved | Exact new Yumi functions | Old/candidate JNI links |
|---|---:|---:|---|
| Original checked-in ARM64 archive | 654/654 | 10 | PASS/PASS |
| Verified R2 ARM64 aggregate | 660/660 | 4 | PASS/PASS |

All four links were AArch64 ELF64, each with four PT_LOAD segments aligned
to 16 KiB, only nine expected public JNI entry points (six actual methods and
three fixture entries), allowed system dynamic dependencies, no TEXTREL.
All ten new ABI symbols were localized in R3. The original archive left all
ten weak absent; R2 localized six and left the remaining four weak absent.
No unexpected symbol, removal or prior symbol-type change was detected.

The exact original source manifest rechecked successfully after compilation.
Both the generated provenance and the per-target input marker record:

- Local source input digest
  `a1cf9f1519bf310d26db66e25815636f3cefc18591c8752dbce7a754e42f5e24`.
- Raw Cargo archive digest
  `fd7d3da6d82393f26f9cda6fcba598aa32a199303c7c174d123b425fdb622935`.

A repeat production build using the matching source/raw archive marker did
not invalidate the two packages, completed Cargo in 0.50s, and produced
byte-identical final archive output. This confirms the cache shortcut
preserves the already-qualified archive when both digests match.
