#!/usr/bin/env bash
set -Eeuo pipefail
here="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd -- "$here/../../.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
rustc="${RUSTC:-rustc}"
headers="${JNI_INCLUDE_ROOT:?Set JNI_INCLUDE_ROOT}"
base="${1:-f04ace45b68add2621f5ff475fdb7a090ba56f4c}"
dir=TMessagesProj/src/main/java/org/telegram/ui/VoiceLive
jni="$root/TMessagesProj/jni"
git -C "$root" show "$base:$dir/VoiceFieldOverlay.java" > "$work/baseline.java"
python3 "$here/generate.py" "$work/baseline.java" "$root/$dir/VoiceFieldOverlay.java" "$work/src"
cat > "$work/lib.rs" <<RUST
extern crate self as yumi_core;
#[path="$jni/yumi-core/src/voice_triplet_sort.rs"]
pub mod voice_triplet_sort;
#[path="$jni/rust-bundle/src/yumi_voice_sort_bridge.rs"]
mod yumi_voice_sort_bridge;
#[unsafe(no_mangle)]pub extern "C" fn yumi_core_abi_version()->u32{1}
RUST
"$rustc" --edition=2024 --test "$work/lib.rs" -o "$work/rust-tests"
"$work/rust-tests"
"$rustc" --edition=2024 --crate-type=staticlib -C opt-level=3 -C codegen-units=1 -C lto=fat -C panic=abort "$work/lib.rs" -o "$work/libsort.a"
cc -shared -O3 -fPIC -Wall -Wextra -Werror -I"$headers" -I"$headers/linux" "$jni/yumi-core/bridge/voice_triplet_sort_jni.c" \
    -Wl,--whole-archive "$work/libsort.a" -Wl,--no-whole-archive -Wl,--version-script="$jni/exports.map" \
    -ldl -lpthread -lm -Wl,--no-undefined -o "$work/libsort-present.so"
cat > "$work/absent.c" <<'C'
#include <stdint.h>
uint32_t yumi_core_abi_version(void){return 1;}
C
cat > "$work/incompatible.c" <<'C'
#include <stdint.h>
#include <stdlib.h>
uint32_t yumi_core_abi_version(void){return 2;}
int32_t yumi_core_voice_triplet_sort_v1(float*p,size_t count){(void)p;(void)count;abort();}
C
sed 's/return 2;/return 1;/' "$work/incompatible.c" > "$work/trap.c"
for mode in absent incompatible trap;do
    cc -shared -O3 -fPIC -Wall -Wextra -Werror -I"$headers" -I"$headers/linux" "$jni/yumi-core/bridge/voice_triplet_sort_jni.c" \
        "$work/$mode.c" -Wl,--version-script="$jni/exports.map" -Wl,--no-undefined -o "$work/libsort-$mode.so"
done
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$work/classes" "$here/VoiceWordProof.java" \
    "$work/src/"*.java "$root/$dir/VoiceDustWordIndex.java" "$root/$dir/VoiceDustTripletSort.java"
java -cp "$work/classes" org.telegram.ui.VoiceLive.VoiceWordOwnerAudit
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.VoiceLive.VoiceWordProof
for mode in absent incompatible;do java -Xcheck:jni -cp "$work/classes" org.telegram.ui.VoiceLive.VoiceWordProof "$work/libsort-$mode.so" fallback;done
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.VoiceLive.VoiceWordProof "$work/libsort-trap.so" trap
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.VoiceLive.VoiceWordProof "$work/libsort-present.so"
for i in 1 2 3;do java -Xms128m -Xmx512m -cp "$work/classes" org.telegram.ui.VoiceLive.VoiceWordProof "$work/libsort-present.so" timing;done
