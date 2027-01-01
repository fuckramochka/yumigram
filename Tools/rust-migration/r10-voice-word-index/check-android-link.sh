#!/usr/bin/env bash
# Isolated Android ELF proof. Does not build libtmessages, APK or execute on device.
set -Eeuo pipefail
here="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd -- "$here/../../.." && pwd)"
jni="$root/TMessagesProj/jni"
ndk="${ANDROID_NDK_HOME:?Set ANDROID_NDK_HOME to pinned r27c}"
llvm="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
rustc="${RUSTC:-rustc}"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
cat > "$work/exports.map" <<'MAP'
{
global: Java_org_telegram_ui_VoiceLive_VoiceDustTripletSort_nativeSort;
local: *;
};
MAP
cat > "$work/lib.rs" <<RUST
extern crate self as yumi_core;
#[path = "$jni/yumi-core/src/voice_triplet_sort.rs"]
pub mod voice_triplet_sort;
#[path = "$jni/rust-bundle/src/yumi_voice_sort_bridge.rs"]
mod yumi_voice_sort_bridge;
#[unsafe(no_mangle)] pub extern "C" fn yumi_core_abi_version() -> u32 { 1 }
RUST
for target in aarch64-linux-android armv7-linux-androideabi i686-linux-android x86_64-linux-android; do
    case "$target" in
        armv7-linux-androideabi) clang=armv7a-linux-androideabi21-clang ;;
        *) clang="${target}21-clang" ;;
    esac
    "$rustc" --edition=2024 --target "$target" -C opt-level=3 -C lto=fat -C codegen-units=1 \
        -C panic=abort -C relocation-model=pic --crate-type=staticlib "$work/lib.rs" -o "$work/libvoicesort.a"
    "$llvm/$clang" -shared -fPIC -O3 -Wall -Wextra -Werror \
        -Wl,--no-undefined -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384 \
        -Wl,--version-script="$work/exports.map" "$jni/yumi-core/bridge/voice_triplet_sort_jni.c" -Wl,--whole-archive "$work/libvoicesort.a" -Wl,--no-whole-archive \
        -ldl -lm -llog -o "$work/libvoicesortjni.so"
    "$llvm/llvm-readelf" -h "$work/libvoicesortjni.so" | grep -F 'Machine:'
    "$llvm/llvm-readelf" -lW "$work/libvoicesortjni.so" | awk '$1=="LOAD"{n++; if($NF!="0x4000") exit 1} END{if(!n) exit 1; print n,"LOAD segments 16KiB aligned"}'
    "$llvm/llvm-nm" -D --defined-only "$work/libvoicesortjni.so" | grep -xE '[[:xdigit:]]+ T Java_org_telegram_ui_VoiceLive_VoiceDustTripletSort_nativeSort'
    echo "PASS $target isolated ELF ABI/link"
    rm -f "$work/libvoicesort.a" "$work/libvoicesortjni.so"
done
