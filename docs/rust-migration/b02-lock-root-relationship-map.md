# B02 — Cargo roots: parent and shipping relationship

Source-only map from the current `optimization` tree (`c350160e9`). “Production-linked” below means referenced by checked-in build scripts/CMake; it is not proof that a particular APK contains the resulting library. No submodules were initialized and no build was run.

| Cargo.lock root | Parent/build relationship | Classification |
|---|---|---|
| `TMessagesProj/jni/rust-bundle` | Primary `tgrust` workspace/staticlib. `build_rust_bundle.sh` builds one `libtgrust.a` per selected Android ABI; `CMakeLists.txt` imports that archive into `tgnet`/`libtmessages`. Its manifest path-depends on `gram-wallet`, `mtproto-ffi`, `twidget_client`, plus the pinned `tlottie`, `tinyasr` and `libprisma` sources. | **Production-linked root.** Primary bundle lock/toolchain boundary. |
| `TMessagesProj/jni/gram-wallet` | Wallet adapter path dependency of `rust-bundle`; its manifest path-depends on the `wallet-engine` gitlink. `build_wallet_engine.sh` regenerates UniFFI C++ bindings from the matching wallet source; the app’s wallet bridge links against `tgrust`. The bundle build, not this script, owns the final combined Rust archive. | **Production-linked member crate**, not a second app archive. |
| `TMessagesProj/jni/twidget/client` | `twidget_client` path dependency of `rust-bundle`. `twidget_client_sources()` in `twidget.cmake` compiles its JNI object into the existing client `tmessages` target, keeping this client share out of the widget engine `.so`. | **Production-linked member crate** in `libtgrust.a`; separate lock from the bundle root. |
| `TMessagesProj/jni/twidget/rust` | Separate Rust workspace; `build_twidget_rust.sh` builds `libtwidget_rust.a`. `twidget.cmake` requires/imports it into the widget target, which becomes the Rust-backed portion of `libtwidget.so`. Its dependencies come from the `twidget/twidget`, `twidget/widget-sandbox`, and `twidget/nova-safe` source gitlinks. | **Production-linked independent build root** for the widget engine, with its own lock/toolchain. |
| `TMessagesProj/jni/yumi-core` | No dependency or source entry found in `rust-bundle/Cargo.toml`, the production Rust build scripts, or CMake. | **Migration candidate only**; untracked, not in app build graph. |
| `TMessagesProj/jni/yumi-search-index` | No dependency or source entry found in `rust-bundle/Cargo.toml`, production Rust build scripts, or CMake. | **Migration candidate only**; untracked, not in app build graph. |
| `Tools/rust-migration/i05-reducer` | Tool-area standalone candidate; no production Rust bundle or CMake reference found. | **Migration candidate only**; not part of shipped native graph. |
| `Tools/rust-migration/f07-text` | Tool-area standalone candidate; no production Rust bundle or CMake reference found. | **Migration candidate only**; not part of shipped native graph. |

## Gitlink relationship

The 29 superproject gitlinks are recorded but all recursive submodule status entries are uninitialized (`-`). Relevant production source relationships are therefore pinned paths/SHAs, not inspected source trees: `wallet-engine` is consumed through `gram-wallet`; `mtproto-engine` and `third_party/libprisma` are path dependencies of the bundle; `tlottie` and `tinyasr` are bundle inputs; and `twidget/twidget`, `twidget/widget-sandbox`, and `twidget/nova-safe` feed the separate widget Rust root. `twidget/client` is a separate bundle path dependency while its implementation sources are in those submodules.

The four candidate locks are local working-tree artifacts. They do not imply that candidate dependencies are approved, that candidate source is reproducibly pinned by a committed parent, or that any candidate code is present in an APK. The production relationship is described by the source build graph; exact artifact membership still needs an APK/ELF receipt.
