#!/usr/bin/env bash
set -Eeuo pipefail
here="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd -- "$here/../../.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
rustc=${RUSTC:-rustc}
headers=${JNI_INCLUDE_ROOT:?Set JNI_INCLUDE_ROOT to real JDK headers}
base="${1:-143b3991e223bcc6a1e252a43b3ee3dda9c41a4f}"
java_dir=TMessagesProj/src/main/java/org/telegram/ui/Components/yumior
jni="$root/TMessagesProj/jni"
git -C "$root" show "$base:$java_dir/YumiorOrbitPhysics.java" > "$work/baseline.java"
python3 "$here/generate.py" "$work/baseline.java" "$root/$java_dir/YumiorDepthOrbitView.java" "$work/src"
cat > "$work/lib.rs" <<RUST
extern crate self as yumi_core;
#[path="$jni/yumi-core/src/yumior_contour.rs"]
pub mod yumior_contour;
#[path="$jni/rust-bundle/src/yumi_yumior_bridge.rs"]
mod yumi_yumior_bridge;
#[unsafe(no_mangle)] pub extern "C" fn yumi_core_abi_version()->u32{1}
RUST
"$rustc" --edition=2024 --test "$work/lib.rs" -o "$work/rust-tests"
"$work/rust-tests"
"$rustc" --edition=2024 --crate-type=staticlib -C opt-level=3 -C codegen-units=1 -C lto=fat -C panic=abort "$work/lib.rs" -o "$work/liborbit.a"
cc -shared -O3 -fPIC -Wall -Wextra -Werror -I"$headers" -I"$headers/linux" "$jni/yumi-core/bridge/yumior_contour_jni.c" \
    -Wl,--whole-archive "$work/liborbit.a" -Wl,--no-whole-archive \
    -Wl,--version-script="$jni/exports.map" -ldl -lpthread -lm -Wl,--no-undefined -o "$work/liborbit-present.so"
cat > "$work/absent.c" <<'C'
#include <stdint.h>
uint32_t yumi_core_abi_version(void){return 1;}
C
cat > "$work/incompatible.c" <<'C'
#include <stdint.h>
#include <stddef.h>
#include <stdlib.h>
uint32_t yumi_core_abi_version(void){return 2;}
int32_t yumi_core_yumior_contour_batch_v1(const float*a,const float*b,const float*c,const float*d,float*e,size_t n){
    (void)a;(void)b;(void)c;(void)d;(void)e;(void)n;abort();
}
C
for mode in absent incompatible; do
    cc -shared -O3 -fPIC -Wall -Wextra -Werror -I"$headers" -I"$headers/linux" "$jni/yumi-core/bridge/yumior_contour_jni.c" \
        "$work/$mode.c" -Wl,--version-script="$jni/exports.map" -Wl,--no-undefined -o "$work/liborbit-$mode.so"
done
for test in OrbitPhysicsAudit.java YumiorOrbitPhysicsCheck.java; do
    git -C "$root" show "$base:Tools/standard-tests/$test" >"$work/src/$test"
done
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$work/classes" \
    "$work/src/"*.java "$root/$java_dir/YumiorOrbitPhysics.java" "$here/OrbitContourParity.java"
java -cp "$work/classes" org.telegram.ui.Components.yumior.OrbitPhysicsAudit
java -cp "$work/classes" YumiorOrbitPhysicsCheck
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.Components.yumior.OrbitContourParity
for mode in absent incompatible; do
    java -Xcheck:jni -cp "$work/classes" org.telegram.ui.Components.yumior.OrbitContourParity "$work/liborbit-$mode.so" fallback
done
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.Components.yumior.ContourStageAudit
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.Components.yumior.ContourStageAudit "$work/liborbit-present.so"
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.Components.yumior.OrbitContourParity "$work/liborbit-present.so"
for i in 1 2 3; do echo "fresh JVM $i"; java -Xms128m -Xmx512m -cp "$work/classes" org.telegram.ui.Components.yumior.OrbitContourParity "$work/liborbit-present.so" timing; done
