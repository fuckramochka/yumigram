# B03 — native Rust boundary map

Status: source/configuration map only. No build, symbol inspection, submodule initialization, or runtime check was performed.

## What the checked-in wiring says

| Source / interface | Build artifact | Native owner/process boundary | Evidence currently available |
| --- | --- | --- | --- |
| `jni/rust-bundle` (`tlottie`, `tinyasr`, `gram-wallet`, `mtproto-ffi`, `twidget_client`, `libprisma`) | `prebuild/lib/${ANDROID_ABI}/libtgrust.a` | Static archive linked into `tgnet`/`libtmessages`; one Rust std/allocator/panic runtime for these bundle crates | Cargo manifest, CMake imported target, and prebuild script |
| `mtproto-engine` (`mtproto-ffi`) | Included in `libtgrust.a` | `EngineHost` / `ConnectionsManagerEngine` route MTProto sessions to the Rust engine; C++ `ConnectionsManager` keeps request admission and related policy | C++ bridge and checked-in engine docs; actual Rust source gitlink not initialized |
| `gram-wallet` | Included in `libtgrust.a` | Generated UniFFI C++20 wrappers plus `wallet_engine_jni` object code linked into `libtmessages` | CMake targets and generated headers; wallet source gitlink not initialized |
| `twidget_client` | Included in `libtgrust.a` | Client share JNI object is added to the client native library; client does not map the widget engine `.so` | `twidget_client_sources()` CMake function and Rust bundle manifest; client source gitlink not initialized |
| Widget engine Rust crate (`jni/twidget/rust`) | Separate `libtwidget_rust.a`, then `libtwidget.so` | Loaded by the isolated widget engine process; separate archive, header, C ABI and process boundary | `twidget/twidget.cmake` and `build_twidget_rust.sh`; widget/Nova source gitlinks not initialized |
| `yumi-core`, `yumi-search-index` | None in the checked-in app build wiring | Isolated worktree candidates only; absent from `rust-bundle/Cargo.toml`, JNI CMake, and bundle build script | Untracked Cargo manifests/source files and source/config search |

## Provenance limit

`git submodule status --recursive` showed 29 gitlinks with leading `-`, meaning their source trees are not checked out here. The parent repository still pins their gitlink revisions. This supports mapping manifest paths, archive imports, CMake targets, and declared bridge ownership; it does not support inspection of those Rust implementations or a source-to-prebuilt equivalence claim.

### Source gitlinks behind the Rust bundle

The following path/SHA bindings are the superproject's recorded gitlinks, not checked-out source revisions. They make the source dependency coverage explicit for the components named above.

| Bundle component | Pinned source path | Superproject gitlink SHA | Checkout |
| --- | --- | --- | --- |
| `mtproto-ffi` | `TMessagesProj/jni/mtproto-engine` | `078496fc16bb32c0a3270b6f9832ff7442c8a572` | Uninitialized |
| `gram-wallet` engine | `TMessagesProj/jni/wallet-engine` | `5c65e47cb8d68727c20d89382d0bc51292486b9a` | Uninitialized |
| `tlottie` | `TMessagesProj/jni/tlottie` | `59164037c284f877c75b9b791d2cdd098b4352a9` | Uninitialized |
| `tinyasr` | `TMessagesProj/jni/tinyasr` | `e20edf8ddb7e5b29e5565ad5bbf35b15285e59f0` | Uninitialized |
| `libprisma` | `TMessagesProj/jni/third_party/libprisma` | `4ecbce04572bfdb8245d353416b997ddb4447960` | Uninitialized |
| Widget engine sources | `TMessagesProj/jni/twidget/twidget` | `fc24c4ebaf8cbdf4ffb4efa9b5ef2fbe504c11f4` | Uninitialized |
| Widget sandbox sources | `TMessagesProj/jni/twidget/widget-sandbox` | `e4601ae1873e5421d46eb4020124241531460adf` | Uninitialized |
| Widget safe dependency | `TMessagesProj/jni/twidget/nova-safe` | `a0d05eaabffd719627c9e7304604d60af04acb32` | Uninitialized |

`gram-wallet`, `twidget_client`, and the application-owned bridge crates are superproject Cargo roots; the listed gitlinks are source dependencies they consume rather than their own checkout roots. This table binds paths to the recorded parent gitlink IDs only; it does not validate submodule content or prebuilt archive identity.

The `tgrust` build script accepts four Android ABIs and imports one static archive per ABI. That script is wiring/provenance evidence, not proof that this checkout rebuilt each archive. The local Android build prerequisites are absent and no build was attempted.

## Safe boundary summary

- `libtgrust.a` is the shared bundle for the listed client-side crates; it is not the isolated widget engine archive.
- Wallet JNI and widget-client JNI are separate C++ bridge targets linked into the existing client library.
- MTProto transport/session ownership already crosses into the existing Rust engine. A migration candidate must not create a second session stack.
- The two `yumi-*` candidates do not alter any shipping archive or JNI boundary in the checked-in build configuration.
