# A01 — baseline integrity audit

**Result: PARTIAL / SOURCE IDENTITY MATCHES / ARTIFACT AND SUBMODULE CONTENTS UNVERIFIED.** This audit checks the declared T32 source identity against the current Git checkout and checks whether a `baseline-manifest.json` is present. It does not verify APK bytes, signer, build environment, or submodule contents.

## Checks performed

| Claim or check | Observed result | Disposition |
|---|---|---|
| T32 source commit | `git rev-parse HEAD` → `c350160e9194215f36eabc895b7c34a916b4791c` | Matches the T32 commit recorded in `YUMIGRAM_RUST_MASTERPLAN.md` and `artifact-baseline.md`. |
| T32 source tree | `git rev-parse HEAD^{tree}` → `fe844f9a3d520a5a073f98ded5bfcce105487af9` | Matches the recorded T32 tree. This identifies the checked-out superproject commit, not a clean working tree or complete submodule contents. |
| Baseline manifest | `rg --files` found no `baseline-manifest.json` in the checkout. | **MISSING.** The masterplan lists it as an output to create; it is not evidence already available. Required toolchain, variant, artifact, native, localization, feature, permission, and plugin ABI fields are therefore not assembled into a manifest. |
| Recursive submodules | `git submodule status --recursive` listed 30 gitlinks; every line began with `-`, meaning the submodule worktrees are not initialized. | **NOT VERIFIED.** The superproject records gitlink SHAs, but the content at those SHAs was not checked out here. Do not treat the submodule contents as locally validated. |
| Working tree | `git status --short` showed one modified tracked file (`Tools/player-tests/MusicLibraryFilterTest.java`) and multiple untracked files/directories, including `FEATURE_PARITY.csv`, `TMessagesProj/jni/yumi-core/`, `TMessagesProj/jni/yumi-search-index/`, `Tools/rust-migration/`, and `docs/`. | HEAD still matches the declared T32 identity, but the current working tree is **not** the T32 tree. These edits are not part of the recorded T32 commit/tree. This audit does not attribute or remove them. |
| Reference APK | `artifact-baseline.md` records the reported T32 APK size and SHA-256 and says the exact APK could not be retrieved; the current tree contains no established candidate APK evidence. | **NOT VERIFIED.** A reported digest is not recomputed proof. Package, signer, ABI contents, native build IDs/alignment, and reproducible-build relation remain unverified against APK bytes. |

## Mismatches and limits

There is no mismatch in the two superproject identifiers: HEAD and its tree match the T32 identifiers written in the masterplan. There is a completeness mismatch if the masterplan's planned manifest or complete recursive checkout is read as already available: neither is present in this checkout. The working tree also contains changes outside that T32 identity, so any build from the current filesystem must record a new source/worktree identity and cannot be labeled as the pristine T32 baseline.

The command output showed 30 uninitialized recursive gitlinks. Their paths and recorded SHAs can be recovered from the command output or `.gitmodules`; this audit intentionally does not initialize them or fetch remote contents. Gitlink identity alone does not establish availability, cleanliness, or buildability of each dependency.

## Required follow-up for a complete A01 baseline

1. Obtain or generate the manifest from the exact source and dependency state used for the APK. Record the source commit/tree, recursive submodule SHAs, toolchain, build variant, lockfiles, and artifact list.
2. Initialize/check out each required gitlink at its recorded SHA in a controlled baseline worktree; record recursive status and verify no submodule is missing or at an unexpected commit.
3. Retrieve the exact T32 APK bytes from the artifact owner or immutable archive, recompute SHA-256 and size, and verify package/version, signer fingerprint, ABI, ELF build IDs/alignment, and other manifest fields against those bytes.
4. Keep the existing modified/untracked workspace state separate from that baseline worktree. Do not overwrite current work to make it appear clean.

## Evidence references

- `YUMIGRAM_RUST_MASTERPLAN.md` §§1, 1.1, 3: declared T32 identity and planned baseline manifest.
- `docs/rust-migration/artifact-baseline.md`: reported APK metadata and missing artifact limitations.
- Commands used: `git rev-parse HEAD HEAD^{tree}`, `git status --short`, `git submodule status --recursive`, and `rg --files | rg 'baseline-manifest|baseline.*manifest'`.
