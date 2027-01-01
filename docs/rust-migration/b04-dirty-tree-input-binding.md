# B04 — Dirty-tree input binding review

**Disposition: BLOCKED / NO CURRENT BUILD INPUT BUNDLE.** This review separates the recorded T32 superproject identity from the current working files that would participate in any local build.

## Observed checkout

- `HEAD` and `origin/optimization` are both `c350160e9194215f36eabc895b7c34a916b4791c`; the superproject tree is the recorded T32 tree.
- The worktree is not clean. It has a modified tracked `Tools/player-tests/MusicLibraryFilterTest.java` plus untracked `FEATURE_PARITY.csv`, `TMessagesProj/jni/yumi-core/`, `TMessagesProj/jni/yumi-search-index/`, `Tools/plugin-tests/check_h04_source_compat.py`, `Tools/plugin-tests/check_h05_synthetic_compat.py`, `Tools/plugin-tests/fixtures/`, `Tools/rust-migration/`, `YUMIGRAM_RUST_BACKLOG.tsv`, `YUMIGRAM_RUST_MASTERPLAN.md`, `design-lab/`, `docs/`, and `раст прогрес.мд`.
- The exact CI #315 APK bytes and raw artifact metadata are not available in this tree. The SHA/size in `artifact-baseline.md` remain reported values, not recomputed values.
- Recursive gitlinks are pinned by the superproject but uninitialized. Gitlink IDs do not bind source contents into a locally inspectable/buildable recursive tree.

## B04 implication

The commit SHA and superproject tree identify the T32 commit only. They do not identify a build from the current filesystem. Any build made with the modified Java test or untracked migration crates/docs/fixtures must be recorded as a distinct worktree input set, including dirty-file hashes, recursive submodule state, lockfiles, toolchain, build command, produced package and signer. It cannot inherit the T32 APK label from `HEAD` alone.

No files were reset, stashed, or removed for this review. No APK was built or downloaded, and no tests or artifact inspection were performed.

## Required binding before local build evidence

1. Preserve the current tree and record `HEAD`, `HEAD^{tree}`, `git status --porcelain=v1`, recursive submodule status, and hashes for every tracked modification and untracked build input.
2. Identify the exact build target and include only files/inputs actually read by that target, while preserving a full tree inventory separately.
3. Bind the source/input manifest, toolchain versions, command and exit code to the produced APK's independently computed size/SHA, package/version, signer, ABIs and native ELF inventory.
4. Keep the T32 reference artifact and any locally built candidate as separate artifact roles; compare them only after both byte identities and provenance are available.

**Current result:** no exact APK bytes, no complete recursive source checkout and no clean/current-tree build receipt; B04/B09 cannot claim an artifact-to-source binding yet.
