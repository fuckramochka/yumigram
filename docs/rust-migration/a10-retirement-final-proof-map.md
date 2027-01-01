# A10 — exact retirement review packet map

**Current disposition: NOT READY.** This map names the files and receipts a future reviewer would need for one bounded retirement proposal. The current workspace has no integrated replacement APK, no deletion diff, no stable-release receipts, and no tested rollback packet. Nothing here approves a deletion.

## Candidate source surfaces visible in this workspace

| Candidate surface | Current source paths | Retirement evidence still needed |
|---|---|---|
| Gift/profile geometry and LRC/waveform helpers | `TMessagesProj/jni/yumi-core/src/geometry.rs`, `lrc.rs`, `waveform.rs`; Java owners include `ProfileGiftOrbit`/`ProfileGiftsView`, player lyric and decoder paths | Pick the actual E05/E06 target; freeze a source-pinned Java oracle; generate approved goldens; bind complete differential and applicable visual/gesture/device receipts to one APK. Geometry-only success cannot retire a solver or Yumior UI path. |
| Music library/search | `TMessagesProj/jni/yumi-core/src/music_index.rs`, `TMessagesProj/jni/yumi-search-index/src/lib.rs`, `Tools/rust-migration/f07-text/` | Freeze Java row and text contracts, including owner generation, order, click identity, text offsets and account reuse; pass Java-versus-Rust vectors; wire F05 only after owner-approved fallback; collect all F09 device receipts. |
| Media range/waveform helper | `TMessagesProj/jni/yumi-core/src/range_math.rs`, `waveform.rs`; production decoder and `FileLoadOperation` remain Java/C owners | Resolve scalar-versus-interleaved PCM and per-chunk semantics; derive vectors from production decoder; prove full-byte parity, lifecycle/fallback and bridge-inclusive performance; collect G08 soak and G09 call receipts. |
| Reducer/search/text candidates | `Tools/rust-migration/i05-reducer/`, `Tools/rust-migration/f07-text/`, `TMessagesProj/jni/yumi-search-index/` | Bind each candidate to a named production owner and one parity ID set; resolve candidate-only event/revision/Unicode risks; prove real owner dispatch/storage and applicable process-recovery behavior. These directories are not evidence of production wiring. |

These are inventory hints, not proof that all direct, reflective, JNI, plugin, generated, or flavor-specific callers have been found. A retirement proposal must rerun the caller inventory on its exact reviewed tree and inspect packaged artifacts.

## Packet required for each proposed removal

1. **Scope and baseline:** one slice, its complete route/action list and parity IDs; base commit/tree, dirty state and recursive submodule SHAs; exact source and toolchain identity.
2. **Caller/deletion inventory:** exact path and symbol for every direct, indirect, reflective, JNI, plugin and build-variant caller; owner; proposed replacement; binary patch, changed-path manifest and hashes. Include a reproducible search method and reviewer disposition.
3. **Replacement proof:** approved Java/native reference oracle and immutable inputs; candidate output and differential results; applicable lifecycle, error, bounds and accessibility results; exact commands, tool versions and exit codes.
4. **Packaged candidate:** package/version/flavor/signer, supported ABIs, native ELF and build IDs, 16 KB checks, matching symbols and independently recomputed APK SHA. Bind every result below to that same exact candidate SHA.
5. **Performance and operations:** measured end-to-end benefit with frozen paired-run policy, no unacceptable regressions, and all applicable soak, memory, UI and device receipts.
6. **Two releases:** two distinct stable release IDs, dates and APK digests after `RUST_DEFAULT`; complete exposure denominator and privacy-safe evidence that old-backend calls were zero for the bounded slice.
7. **Rollback and data compatibility:** retained rollback artifact identity; supported-device install/disable rehearsal; synthetic state before/after checks; schema, signer, route and launch results; exact commands and sanitized logs.
8. **Independent decisions:** parity, Android/API, native/build, QA/device, security/privacy and release-owner findings; unresolved severity and owner; explicit approval of the exact post-removal diff hash and post-removal APK SHA.

`RUST_DEFAULT` means the Rust slice is selected while the legacy fallback stays available. `RETIRED` is separate and requires all packet items, both stable releases and explicit approval. Do not remove the plugin ABI facade or unrelated shared engines as part of a slice proposal.

## Current workspace evidence limits

- HEAD and `origin/optimization` are both `c350160e9194215f36eabc895b7c34a916b4791c`; the worktree contains user-owned and migration changes, so the commit alone does not identify candidate state.
- Candidate Rust crates and reports are untracked; they are not wired into the production JNI/CMake path.
- APK bytes for the referenced CI run are unavailable here; package, signer, ABI and native-symbol assertions cannot be recomputed from that report alone.
- No exact deletion diff, two stable-release history, same-candidate device receipts or rollback rehearsal exists in this checkout.

Source cross-checks: `a10-retirement-evidence-crosswalk.md`, `a10-owner-review-checklist.md`, `g10-retirement-change-set-fields.md`, `g10-retirement-gate-crosswalk.md`, and the candidate paths listed above. No source was deleted or changed by this map.
