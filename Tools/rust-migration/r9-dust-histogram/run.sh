#!/usr/bin/env bash
set -Eeuo pipefail
here="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd -- "$here/../../.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
headers="${JNI_INCLUDE_ROOT:?Set JNI_INCLUDE_ROOT}"
rustc="${RUSTC:-rustc}"
base="${1:-f04ace45b68add2621f5ff475fdb7a090ba56f4c}"
git -C "$root" show "$base:TMessagesProj/src/main/java/org/telegram/ui/Components/ChatActivityEnterView.java" > "$work/baseline.java"
dir=TMessagesProj/src/main/java/org/telegram/ui/Components
python3 "$here/generate.py" "$work/baseline.java" "$root/$dir/ChatActivityEnterView.java" "$work/DustLegacy.java"
"$rustc" --edition=2024 --crate-type=staticlib -C opt-level=3 -C lto=fat -C codegen-units=1 -C panic=abort "$here/hist.rs" -o "$work/libdust.a"
cc -shared -O3 -fPIC -I"$headers" -I"$headers/linux" -Wall -Wextra -Werror "$here/hist_jni.c" "$work/libdust.a" \
  -ldl -lpthread -lm -Wl,--no-undefined -o "$work/libdustjni.so"
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$work/classes" "$work/DustLegacy.java" "$here/DustProof.java" "$root/$dir/VoiceDustQuantiles.java"
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.Components.DustProof "$work/libdustjni.so"
for i in 1 2 3;do java -Xms128m -Xmx512m -cp "$work/classes" org.telegram.ui.Components.DustProof "$work/libdustjni.so" timing;done
