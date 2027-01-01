# A06 export-path crosswalk

This source-only crosswalk records how a future Rust C entry point would have to survive the existing archive and shared-library pipeline. No build, symbol dump, or APK inspection was run.

## Concrete path in this tree

1. `jni/prebuild/build_rust_bundle.sh` builds `libtgrust.a`, relocatably links its members into `tgrust.o`, then runs `llvm-objcopy --wildcard` with an explicit `--keep-global-symbol` allowlist. The current list includes `tlottie_*`, `tinyasr_*`, `tinylid_*`, `mt_*`, `twc_*`, `prisma_*`, and wallet/Gram UniFFI patterns. A new feature prefix would need an intentional allowlist entry or its C symbol would not stay global in the emitted archive.
2. `jni/CMakeLists.txt` imports `prebuild/lib/${ANDROID_ABI}/libtgrust.a` as `tgrust`. It links that archive to `tgnet`; the final `tmessages.49` target also links `tgnet`, `tgrust`, and `wallet_engine_jni`. The wallet wrapper is an existing example: a separately compiled JNI object library is linked into the app shared object.
3. The final `tmessages.49` target uses hidden visibility, section GC/LTO, and `exports.map`. The map exports `Java_*`, `JNI_OnLoad`, and `JNI_OnUnload`; everything else is local. A direct C function from the archive is therefore not a public dynamic symbol under the current map.
4. `NativeLoader` loads the application native library (`tmessages.49`) via `System.loadLibrary`; there is no separate generic Rust-kernel library load path in the inspected owner. Existing JNI entry points live in C/C++ sources compiled into that library.

## Exact design choice needed

- **Preferred internal path to evaluate:** add a C-compatible declaration/implementation under the aggregate Rust crate, retain its prefixed symbol in the objcopy allowlist, add a matching native adapter object/source to CMake, and call that adapter through a Java `native` method. The final exported entry is then a `Java_*` JNI symbol allowed by `exports.map`; the Rust C function can remain local in the final `.so` if the adapter resolves it during link.
- **If Java calls a direct C symbol:** that symbol needs an explicit `exports.map` entry as well as the objcopy allowlist entry. Adding it only to the static archive is insufficient; the version script currently localizes non-JNI names.
- **If using another `.so`:** define its target, packaging ABI filters, `System.loadLibrary` owner/order, and failure behavior separately. No such general-purpose library target is present for the proposed slice. `twidget` has its own shared library and export map, but that is a separate owner/surface, not an implicit selector route.

## Build and retention constraints

- The exported Rust API must have a stable prefix and matching header/ABI declaration. Rust `pub fn` APIs in the untracked candidate crates do not themselves create C symbols.
- Archive retention and final shared-object visibility are separate gates: objcopy allowlist preserves selected archive globals, CMake must reference the member so LTO/section GC retains it, and the final version script decides dynamic visibility.
- A JNI-only wrapper avoids widening the public dynamic C surface, but still needs exact Java signature, registration or name-mangled export, calling convention, error mapping, and artifact-level symbol/DEX evidence.
- A06/B05 remain design-only: no generic handshake source/header/call site is present, and there is no evidence that a new symbol survives a supported-ABI Android build. The host's missing Android build tools further prevent confirming these constraints here.
