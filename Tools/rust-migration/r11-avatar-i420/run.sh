#!/usr/bin/env bash
set -Eeuo pipefail
here="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd -- "$here/../../.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
headers="${JNI_INCLUDE_ROOT:?Set JNI_INCLUDE_ROOT}"
rustc="${RUSTC:-rustc}"
base="${1:-f04ace45b68add2621f5ff475fdb7a090ba56f4c}"
git -C "$root" show "$base:TMessagesProj/src/main/java/org/telegram/ui/Components/voip/RtmpStreamPipContent.java" > "$work/baseline.java"
python3 "$here/generate.py" "$work/baseline.java" "$work/AvatarI420Legacy.java" "$root/TMessagesProj/src/main/java/org/telegram/ui/Components/voip/RtmpStreamPipContent.java"
jni="$root/TMessagesProj/jni"
cat > "$work/lib.rs" <<RUST
extern crate self as yumi_core;
#[path = "$jni/yumi-core/src/avatar_i420.rs"]
pub mod avatar_i420;
#[path = "$jni/rust-bundle/src/yumi_avatar_i420_bridge.rs"]
mod yumi_avatar_i420_bridge;
#[unsafe(no_mangle)] pub extern "C" fn yumi_core_abi_version() -> u32 { 1 }
RUST
"$rustc" --edition=2024 --test "$work/lib.rs" -o "$work/rusttest"
"$work/rusttest"
"$rustc" --edition=2024 --crate-type=staticlib -C opt-level=3 -C codegen-units=1 -C lto=fat -C panic=abort "$work/lib.rs" -o "$work/libi420.a"
cc -shared -O3 -fPIC -Wall -Wextra -Werror -I"$headers" -I"$headers/linux" "$jni/yumi-core/bridge/avatar_i420_jni.c" -Wl,--whole-archive "$work/libi420.a" -Wl,--no-whole-archive \
    -ldl -lpthread -lm -Wl,--no-undefined -o "$work/libi420jni.so"
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$work/classes" "$work/AvatarI420Legacy.java" "$root/TMessagesProj/src/main/java/org/telegram/ui/Components/voip/AvatarI420Kernel.java" "$here/I420Proof.java"
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.Components.voip.I420Proof "$work/libi420jni.so"
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.Components.voip.I420Proof "$work/libi420jni.so" fallback
for i in 1 2 3;do java -Xms128m -Xmx512m -cp "$work/classes" org.telegram.ui.Components.voip.I420Proof "$work/libi420jni.so" warm;done
for m in 0 1 2 2 1 0 0 1 2;do java -Xms128m -Xmx512m -cp "$work/classes" org.telegram.ui.Components.voip.I420Proof "$work/libi420jni.so" "$m";done

for variant in absent incompatible trap;do
    case "$variant" in
        absent) version=1;symbol='' ;;
        incompatible) version=2;symbol='int yumi_core_avatar_i420_v1(void){abort();}' ;;
        trap) version=1;symbol='int yumi_core_avatar_i420_v1(void){abort();}' ;;
    esac
    printf '#include <stdlib.h>\nunsigned int yumi_core_abi_version(void){return %s;}\n%s\n' "$version" "$symbol" > "$work/fallback.c"
    cc -shared -O3 -fPIC -Wall -Wextra -Werror -I"$headers" -I"$headers/linux" "$jni/yumi-core/bridge/avatar_i420_jni.c" "$work/fallback.c" -Wl,--no-undefined -o "$work/$variant.so"
    mode=fallback
    if [[ "$variant" == trap ]];then mode=off;fi
    java -Xcheck:jni -cp "$work/classes" org.telegram.ui.Components.voip.I420Proof "$work/$variant.so" "$mode"
done
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.Components.voip.I420Proof missing fallback
