#!/usr/bin/env bash
set -Eeuo pipefail
here="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd -- "$here/../../.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
rustc="${RUSTC:-rustc}"
headers="${JNI_INCLUDE_ROOT:?Set JNI_INCLUDE_ROOT to real JNI headers}"
base="${1:-f04ace45b68add2621f5ff475fdb7a090ba56f4c}"
dir=TMessagesProj/src/main/java/org/telegram/utils/roundvideo
jni="$root/TMessagesProj/jni"
git -C "$root" show "$base:$dir/RoundVideoRenderer.java" > "$work/baseline.java"
git -C "$root" show "$base:$dir/RoundVideoShapes.java" > "$work/RoundVideoShapes.java"
python3 "$here/generate.py" "$work/baseline.java" "$root/$dir/RoundVideoRenderer.java" "$root/$dir/RoundVideoInsetKernel.java" "$work/src"
cat > "$work/lib.rs" <<RUST
extern crate self as yumi_core;
#[path="$jni/yumi-core/src/round_inset.rs"]
pub mod round_inset;
#[path="$jni/rust-bundle/src/yumi_round_inset_bridge.rs"]
mod yumi_round_inset_bridge;
#[unsafe(no_mangle)]pub extern "C" fn yumi_core_abi_version()->u32{1}
RUST
"$rustc" --edition=2024 --test "$work/lib.rs" -o "$work/rust-tests"
"$work/rust-tests"
"$rustc" --edition=2024 --crate-type=staticlib -C opt-level=3 -C codegen-units=1 -C lto=fat -C panic=abort "$work/lib.rs" -o "$work/libinset.a"
cc -shared -O3 -fPIC -Wall -Wextra -Werror -I"$headers" -I"$headers/linux" "$jni/yumi-core/bridge/round_inset_jni.c" \
    -Wl,--whole-archive "$work/libinset.a" -Wl,--no-whole-archive -Wl,--version-script="$jni/exports.map" \
    -ldl -lpthread -lm -Wl,--no-undefined -o "$work/libinset-present.so"
cat > "$work/absent.c" <<'C'
#include <stdint.h>
uint32_t yumi_core_abi_version(void){return 1;}
C
cat > "$work/incompatible.c" <<'C'
#include <stdint.h>
#include <stdlib.h>
uint32_t yumi_core_abi_version(void){return 2;}
int32_t yumi_core_round_inset_project_v1(const float*a,const float*b,const float*c,float x,float y,float z,float*out){
    (void)a;(void)b;(void)c;(void)x;(void)y;(void)z;(void)out;abort();
}
C
for mode in absent incompatible;do
    cc -shared -O3 -fPIC -Wall -Wextra -Werror -I"$headers" -I"$headers/linux" "$jni/yumi-core/bridge/round_inset_jni.c" \
        "$work/$mode.c" -Wl,--version-script="$jni/exports.map" -Wl,--no-undefined -o "$work/libinset-$mode.so"
done
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$work/classes" \
    "$work/src/"*.java "$work/RoundVideoShapes.java" "$root/$dir/RoundVideoInsetKernel.java" "$here/RoundInsetProof.java"
java -Xcheck:jni -cp "$work/classes" org.telegram.utils.roundvideo.RoundInsetProof
for mode in absent incompatible;do
    java -Xcheck:jni -cp "$work/classes" org.telegram.utils.roundvideo.RoundInsetProof "$work/libinset-$mode.so" fallback
done
java -Xcheck:jni -cp "$work/classes" org.telegram.utils.roundvideo.RoundInsetOwnerAudit
java -Xcheck:jni -cp "$work/classes" org.telegram.utils.roundvideo.RoundInsetOwnerAudit "$work/libinset-present.so"
java -Xcheck:jni -cp "$work/classes" org.telegram.utils.roundvideo.RoundInsetProof "$work/libinset-present.so"
for i in 1 2 3;do echo "fresh JVM $i";java -Xms128m -Xmx512m -cp "$work/classes" org.telegram.utils.roundvideo.RoundInsetProof "$work/libinset-present.so" timing;done
