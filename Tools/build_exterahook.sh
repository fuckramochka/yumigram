#!/usr/bin/env bash
# Turn the vendored ExteraHook Prefab archives into its Android JNI library.
set -euo pipefail

if [[ $# -lt 1 || $# -gt 2 ]]; then
    echo "Usage: $0 /path/to/android-ndk-r29 [output.so]" >&2
    exit 2
fi

repo="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
if [[ "$(uname -s)" == Darwin ]]; then
    host=darwin-x86_64
else
    host=linux-x86_64
fi
tools="$1/toolchains/llvm/prebuilt/$host/bin"
compiler="$tools/aarch64-linux-android24-clang++"
output="${2:-$repo/TMessagesProj/src/main/jniLibs/arm64-v8a/libexterahook.so}"
maven="$repo/Tools/maven"
hook="$maven/com/exteragram/hook/hook-core/1.0.0/hook-core-1.0.0.aar"
lsplant="$maven/com/exteragram/hook/thirdparty/lsplant/6.4-extera.8/lsplant-6.4-extera.8.aar"
shadowhook="$maven/com/bytedance/android/shadowhook/2.0.1/shadowhook-2.0.1.aar"

work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

unzip -p "$hook" prefab/modules/exterahook/include/exterahook.h > "$work/exterahook.h"
unzip -p "$hook" prefab/modules/exterahook/libs/android.arm64-v8a/libexterahook.a > "$work/libexterahook.a"
unzip -p "$lsplant" prefab/modules/lsplant/libs/android.arm64-v8a/liblsplant.a > "$work/liblsplant.a"
unzip -p "$lsplant" prefab/modules/dex_builder_static/libs/android.arm64-v8a/libdex_builder_static.a > "$work/libdex_builder_static.a"
unzip -p "$shadowhook" jni/arm64-v8a/libshadowhook.so > "$work/libshadowhook.so"
unzip -p "$hook" jni/arm64-v8a/libc++_shared.so > "$work/libc++_shared.so"

cat > "$work/jni.cpp" <<'CPP'
#include "exterahook.h"

extern "C" JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *) {
    return ExteraHookJniOnLoad(vm);
}

extern "C" JNIEXPORT void JNICALL JNI_OnUnload(JavaVM *vm, void *) {
    ExteraHookJniOnUnload(vm);
}
CPP

# LSPlant ships LLVM bitcode here and must be linked with the matching NDK.
"$compiler" -fPIC -O2 -shared -nostdlib++ -Wl,-soname,libexterahook.so \
    -Wl,--no-undefined,--exclude-libs,ALL,-z,max-page-size=16384 \
    "$work/jni.cpp" -Wl,--start-group "$work/libexterahook.a" "$work/liblsplant.a" \
    "$work/libdex_builder_static.a" -Wl,--end-group "$work/libshadowhook.so" \
    "$work/libc++_shared.so" -llog -lz -o "$work/libexterahook.so"
"$tools/llvm-strip" --strip-unneeded "$work/libexterahook.so"
mkdir -p "$(dirname "$output")"
cp "$work/libexterahook.so" "$output"
