# B03 — existing Rust inventory freshness

**Status: read-only source crosswalk.** Checked against current `optimization` HEAD `c350160e9` and the available worktree on 2027-01-01. No builds or tests were run.

## Material boundaries to carry forward

### Rust source submodules are pinned but not checked out here

The inventory correctly identifies the `tgrust`/wallet/twidget architecture from tracked manifests, bridge code, CMake, and prebuild scripts. However, the Rust source dependencies those files name are not present in this working tree. `git submodule status` marks these gitlinks with a leading `-`: `mtproto-engine`, `tlottie`, `tinyasr`, `wallet-engine`, `third_party/libprisma`, `twidget/twidget`, `twidget/widget-sandbox`, and `twidget/nova-safe` (among other JNI submodules).

This means the current checkout supports an audit of wiring and pinned gitlink revisions, but not direct inspection of those upstream crate implementations or a source-to-prebuilt comparison. The inventory already defers full feature/API inventory and reproduction to follow-up tasks; add this checkout availability caveat anywhere its manifest-based dependency listing might be read as inspected source behavior. No submodules were initialized as part of this audit.

### Two new Rust worktree crates are outside the existing app bundle

The worktree now contains untracked `TMessagesProj/jni/yumi-core` and `TMessagesProj/jni/yumi-search-index`. Their crate comments describe them as isolated candidates, and their manifests have no dependencies. Neither appears in `rust-bundle/Cargo.toml`, `TMessagesProj/jni/CMakeLists.txt`, the prebuild scripts, or the JNI bridge inventory checked here. They therefore do not change the existing `libtgrust.a`, `libtmessages`, or `libtwidget.so` integration boundary. Treat them as separate, unintegrated worktree candidates; do not count them as shipping Rust engine functionality or evidence of app behavior.

## Claims that remain current

- `rust-bundle/Cargo.toml` still defines the isolated `tgrust` static library and lists tlottie, tinyasr, gram-wallet, mtproto-ffi, twidget_client, and libprisma. `jni/CMakeLists.txt` still imports `libtgrust.a`; the wallet C++20 wrapper/JNI object is separate from the MTProto and twidget interfaces.
- `twidget/twidget.cmake` still describes and wires a distinct `libtwidget_rust.a` into the isolated widget engine library. The client-share bridge is separately compiled into the client library and calls into `tgrust`; these are not one process/artifact boundary.
- The inventory’s statements about release profile settings, Rust toolchain pins, generated headers, and archive provenance are structurally supported by the manifests/scripts present in the checkout. They remain provenance/wiring evidence, not proof that the pinned upstream sources were rebuilt or that runtime behavior/performance was exercised.
- The inventory’s recorded branch and HEAD match the current Git state during this check. The two `yumi-*` directories are untracked additions and do not alter that committed snapshot.

## Scope

This note captures freshness boundaries only. It does not revise the feature inventory, infer product behavior from candidate crates, initialize missing submodules, or claim ABI/runtime/performance validation.
