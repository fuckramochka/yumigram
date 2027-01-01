#!/usr/bin/env bash
# Exact pre-change source oracle vs actual current production helper and JNI.
set -Eeuo pipefail
here="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd -- "$here/../../.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf -- "$work"' EXIT
rustc=${RUSTC:-rustc}
cc=${CC:-cc}
java=${JAVA:-java}
headers=${JNI_INCLUDE_ROOT:?Set JNI_INCLUDE_ROOT to the OpenJDK include directory}
jni="$root/TMessagesProj/jni"
music="$root/TMessagesProj/src/main/java/org/telegram/ui/music"
baseline="${1:-f04ace45b68add2621f5ff475fdb7a090ba56f4c}"
# A reference source from a named immutable commit, not the just-edited Java
# helper. Only Bitmap ingress/egress is removed; integer loop bodies exact.
git -C "$root" show "$baseline:TMessagesProj/src/main/java/org/telegram/ui/music/ArtworkPalette.java" > "$work/baseline.java"
python3 - "$work/baseline.java" "$work/ArtworkBlurLegacy.java" "$music/ArtworkPalette.java" "$music/ArtworkBlur.java" <<'PY'
import pathlib, sys
src = pathlib.Path(sys.argv[1]).read_text()
def method(text, signature):
    start = text.index(signature)
    end = text.index("{", start) + 1
    depth = 1
    while depth:
        depth += (text[end] == "{") - (text[end] == "}")
        end += 1
    return text[start:end]
m = method(src, "private static Bitmap fastGaussianBlur(")
loop = m[m.index("for (int pass"):m.index("Bitmap out =")]
legacy_horizontal = method(src, "private static void blurHorizontal(")
legacy_vertical = method(src, "private static void blurVertical(")
pathlib.Path(sys.argv[2]).write_text("package org.telegram.ui.music; final class ArtworkBlurLegacy {\n"
    + "static void blur(int[] in, int w, int h, int radius) { int[] tmp = new int[w*h]; " + loop + "}\n"
    + legacy_horizontal + "\n" + legacy_vertical + "\n}\n")
caller = pathlib.Path(sys.argv[3]).read_text()
helper = pathlib.Path(sys.argv[4]).read_text()
assert "ArtworkBlur.apply(in, w, h, radius, BuildConfig.YUMI_CORE_QA_EXPERIMENT);" in method(caller, "private static Bitmap fastGaussianBlur(")
assert "fastGaussianBlur(saturated, 6)" in caller and "Bitmap.createScaledBitmap(source, 64, 64, true)" in caller
assert method(helper, "private static void blurHorizontal(") == legacy_horizontal
assert method(helper, "private static void blurVertical(") == legacy_vertical
print("PASS actual QA caller, fixed shape and unchanged fallback loop source")
PY
"$rustc" --edition=2024 --test "$jni/yumi-core/src/artwork_blur.rs" -o "$work/rust-tests"
"$work/rust-tests"
cat > "$work/lib.rs" <<RUST
extern crate self as yumi_core;
#[path = "$jni/yumi-core/src/artwork_blur.rs"]
pub mod artwork_blur;
#[path = "$jni/rust-bundle/src/yumi_artwork_bridge.rs"]
mod yumi_artwork_bridge;
#[unsafe(no_mangle)] pub extern "C" fn yumi_core_abi_version() -> u32 { 1 }
RUST
"$rustc" --edition=2024 --test "$work/lib.rs" -o "$work/ffi-tests"
"$work/ffi-tests"
"$rustc" --edition=2024 -C opt-level=3 -C lto=fat -C codegen-units=1 -C panic=abort --crate-type=staticlib \
    "$work/lib.rs" -o "$work/libartwork.a"
"$cc" -O3 -Wall -Wextra -Werror -shared -fPIC -I"$headers" -I"$headers/linux" \
    "$jni/yumi-core/bridge/artwork_blur_jni.c" -Wl,--whole-archive "$work/libartwork.a" -Wl,--no-whole-archive \
    -Wl,--no-undefined -Wl,--version-script="$jni/exports.map" -ldl -lpthread -lm -o "$work/libartwork-present.so"
# Existing ABI=1 without new optional symbol and incompatible ABI with a
# deliberately aborting stub: neither may accidentally call the new kernel.
cat > "$work/absent.c" <<'C'
#include <stdint.h>
uint32_t yumi_core_abi_version(void) { return 1; }
C
cat > "$work/incompatible.c" <<'C'
#include <stdint.h>
#include <stdlib.h>
uint32_t yumi_core_abi_version(void) { return 2; }
int32_t yumi_core_artwork_blur_64x64_v1(uint32_t *input, size_t len) {
    (void)input; (void)len; abort();
}
C
sed "s/return 2;/return 1;/" "$work/incompatible.c" > "$work/default-trap.c"
for mode in absent incompatible default-trap; do
    "$cc" -O3 -Wall -Wextra -Werror -shared -fPIC -I"$headers" -I"$headers/linux" \
        "$jni/yumi-core/bridge/artwork_blur_jni.c" "$work/$mode.c" -Wl,--no-undefined \
        -Wl,--version-script="$jni/exports.map" -o "$work/libartwork-$mode.so"
done
mkdir "$work/classes"
"$java" -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$work/classes" \
    "$work/ArtworkBlurLegacy.java" "$music/ArtworkBlur.java" "$here/ArtworkBlurParity.java"
"$java" -Xcheck:jni -cp "$work/classes" org.telegram.ui.music.ArtworkBlurParity
for mode in absent incompatible; do
    "$java" -Xcheck:jni -cp "$work/classes" org.telegram.ui.music.ArtworkBlurParity "$work/libartwork-$mode.so" fallback
done
"$java" -Xcheck:jni -cp "$work/classes" org.telegram.ui.music.ArtworkBlurParity "$work/libartwork-default-trap.so" default
"$java" -Xcheck:jni -Xms128m -Xmx512m -cp "$work/classes" org.telegram.ui.music.ArtworkBlurParity "$work/libartwork-present.so"
for i in 1 2 3; do
    echo "timing fresh JVM $i:"
    "$java" -Xms128m -Xmx512m -cp "$work/classes" org.telegram.ui.music.ArtworkBlurParity "$work/libartwork-present.so" timing
done
