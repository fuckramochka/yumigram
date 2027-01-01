#!/usr/bin/env bash
set -Eeuo pipefail
here="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd -- "$here/../../.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
rustc="${RUSTC:-rustc}"
headers="${JNI_INCLUDE_ROOT:?Set JNI_INCLUDE_ROOT to JNI headers}"
"$rustc" --edition=2024 --crate-type=staticlib -C opt-level=3 -C codegen-units=1 -C lto=fat -C panic=abort "$here/parser.rs" -o "$work/libparser.a"
cc -shared -O3 -fPIC -Wall -Wextra -Werror -I"$headers" -I"$headers/linux" "$here/parser_jni.c" "$work/libparser.a" \
    -ldl -lpthread -lm -Wl,--no-undefined -o "$work/libparserjni.so"
base="${1:-f04ace45b68add2621f5ff475fdb7a090ba56f4c}"
music=TMessagesProj/src/main/java/org/telegram/ui/music
git -C "$root" show "$base:$music/MusicLibraryController.java" > "$work/baseline.java"
python3 "$here/generate.py" "$work/baseline.java" "$root/$music/MusicLibraryController.java" "$work/MusicReferenceOwnerProof.java"
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$work/classes"     "$here/MusicReferenceProof.java" "$root/$music/MusicReferenceParser.java" "$work/MusicReferenceOwnerProof.java"
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.music.MusicReferenceProof "$work/libparserjni.so"
for i in 1 2 3; do java -Xms128m -Xmx512m -cp "$work/classes" org.telegram.ui.music.MusicReferenceProof "$work/libparserjni.so" timing; done
