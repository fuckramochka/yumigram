#!/usr/bin/env bash
set -Eeuo pipefail
here="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd -- "$here/../../.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
headers="${JNI_INCLUDE_ROOT:?Set JNI_INCLUDE_ROOT to real JNI headers}"
rustc="${RUSTC:-rustc}"
base="${1:-f04ace45b68add2621f5ff475fdb7a090ba56f4c}"
dir=TMessagesProj/src/main/java/org/telegram/ui/Components/Paint/Views
jni="$root/TMessagesProj/jni"
git -C "$root" show "$base:$dir/StickerMakerView.java" > "$work/baseline.java"
python3 "$here/generate.py" "$work/baseline.java" "$root/$dir/StickerMakerView.java" "$work/src"
cat > "$work/lib.rs" <<RUST
extern crate self as yumi_core;
#[path="$jni/yumi-core/src/sticker_boundary.rs"]
pub mod sticker_boundary;
#[path="$jni/rust-bundle/src/yumi_sticker_boundary_bridge.rs"]
mod yumi_sticker_boundary_bridge;
#[unsafe(no_mangle)]pub extern "C" fn yumi_core_abi_version()->u32{1}
RUST
"$rustc" --edition=2024 --test "$work/lib.rs" -o "$work/rust-tests"
"$work/rust-tests"
"$rustc" --edition=2024 --crate-type=staticlib -C opt-level=3 -C codegen-units=1 -C lto=fat -C panic=abort "$work/lib.rs" -o "$work/libboundary.a"
cc -shared -O3 -fPIC -Wall -Wextra -Werror -I"$headers" -I"$headers/linux" "$jni/yumi-core/bridge/sticker_boundary_jni.c" \
    -Wl,--whole-archive "$work/libboundary.a" -Wl,--no-whole-archive -Wl,--version-script="$jni/exports.map" \
    -ldl -lpthread -lm -Wl,--no-undefined -o "$work/libboundary-present.so"
cat > "$work/absent.c" <<'C'
#include <stdint.h>
uint32_t yumi_core_abi_version(void){return 1;}
C
cat > "$work/incompatible.c" <<'C'
#include <stdint.h>
#include <stdlib.h>
uint32_t yumi_core_abi_version(void){return 2;}
int32_t yumi_core_sticker_boundary_v1(const int32_t*p,size_t w,size_t h,int32_t*out){
    (void)p;(void)w;(void)h;(void)out;abort();
}
C
sed 's/return 2;/return 1;/' "$work/incompatible.c" > "$work/trap.c"
cat > "$work/bad-output.c" <<'C'
#include <stdint.h>
#include <stddef.h>
uint32_t yumi_core_abi_version(void){return 1;}
int32_t yumi_core_sticker_boundary_v1(const int32_t*p,size_t w,size_t h,int32_t*out){
    (void)p;for(size_t i=0;i<2*(w+h);i++)out[i]=2147483647;
    return 1;
}
C
for mode in absent incompatible trap bad-output;do
    cc -shared -O3 -fPIC -Wall -Wextra -Werror -I"$headers" -I"$headers/linux" "$jni/yumi-core/bridge/sticker_boundary_jni.c" \
        "$work/$mode.c" -Wl,--version-script="$jni/exports.map" -Wl,--no-undefined -o "$work/libboundary-$mode.so"
done
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$work/classes" \
    "$work/src/"*.java "$here/StickerBoundaryProof.java" "$root/$dir/StickerMaskBoundary.java"
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.Components.Paint.Views.StickerBoundaryProof
for mode in absent incompatible bad-output;do
    java -Xcheck:jni -cp "$work/classes" org.telegram.ui.Components.Paint.Views.StickerBoundaryProof "$work/libboundary-$mode.so" fallback
done
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.Components.Paint.Views.StickerBoundaryProof "$work/libboundary-trap.so" trap
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.Components.Paint.Views.StickerBoundaryProof "$work/libboundary-present.so"
for i in 1 2 3;do java -Xms128m -Xmx512m -cp "$work/classes" org.telegram.ui.Components.Paint.Views.StickerBoundaryProof "$work/libboundary-present.so" timing;done
