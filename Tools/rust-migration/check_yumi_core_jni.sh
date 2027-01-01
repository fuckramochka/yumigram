#!/usr/bin/env bash
# Qualified host proof: actual Rust bridge and C JNI, actual Java owners.
# Tests the same one-object aggregate/weak symbol model as build_rust_bundle.sh,
# not the full Android libtmessages or an Android/device performance receipt.
set -Eeuo pipefail
root=$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)
jni="$root/TMessagesProj/jni"
music="$root/TMessagesProj/src/main/java/org/telegram/ui/music"
tests="$root/Tools/player-tests"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cargo=${CARGO:-cargo}
rustc=${RUSTC:-rustc}
javac=${JAVAC:-javac}
java=${JAVA:-java}
cc=${CC:-cc}
ld=${LD:-ld}
objcopy=${OBJCOPY:-objcopy}
ar=${AR:-ar}
nm=${NM:-nm}

pin=$(sed -n 's/^channel = "\(.*\)"$/\1/p' "$jni/rust-bundle/rust-toolchain.toml")
if [[ $("$rustc" --version | cut -d' ' -f2) != "$pin" ]]; then
    echo "Install/use pinned Rust $pin before running the bridge test" >&2
    exit 1
fi
header_root=${JNI_INCLUDE_ROOT:-}
if [[ -z "$header_root" ]]; then
    java_home=${JAVA_HOME:-}
    if [[ -z "$java_home" ]]; then
        java_home=$(dirname "$(dirname "$(readlink -f "$(command -v "$javac")")")")
    fi
    header_root="$java_home/include"
fi
header_platform=${JNI_INCLUDE_PLATFORM:-"$header_root/linux"}
if [[ ! -f "$header_root/jni.h" || ! -f "$header_platform/jni_md.h" ]]; then
    echo "Set JNI_INCLUDE_ROOT and JNI_INCLUDE_PLATFORM to real OpenJDK JNI headers" >&2
    exit 1
fi

# Use the production module unchanged, with a dependency closure consisting of
# the existing dependency-free yumi-core only. The anchor below stands for an
# established strong tgrust reference (e.g. the real tlottie API).
mkdir -p "$tmp/bundle/src" "$tmp/classes"
cat > "$tmp/bundle/Cargo.toml" <<TOML
[package]
name = "yumi-bridge-host"
version = "0.1.0"
edition = "2024"
[lib]
crate-type = ["staticlib"]
[dependencies]
yumi-core = { path = "$jni/yumi-core" }
[profile.release]
opt-level = 3
codegen-units = 1
lto = "fat"
panic = "abort"
TOML
cat > "$tmp/bundle/src/lib.rs" <<RUST
extern crate yumi_core;
#[path = "$jni/rust-bundle/src/yumi_bridge.rs"]
mod yumi_bridge;
#[unsafe(no_mangle)]
pub extern "C" fn yumi_test_existing_anchor() -> i32 { 1 }
RUST

export CARGO_TARGET_DIR="$tmp/target"
"$cargo" generate-lockfile --offline --manifest-path "$tmp/bundle/Cargo.toml"
"$cargo" build --offline --locked --release --manifest-path "$tmp/bundle/Cargo.toml"
"$ld" -r --whole-archive "$tmp/target/release/libyumi_bridge_host.a" -o "$tmp/tgrust.o"
"$objcopy" --wildcard --keep-global-symbol='yumi_core_*' \
    --keep-global-symbol='yumi_test_existing_anchor' "$tmp/tgrust.o"
"$ar" rcD "$tmp/libtgrust-present.a" "$tmp/tgrust.o"

for symbol in abi_version lrc_parse_v1 free_bytes_v1 music_project_utf16_v1 \
        waveform_accumulate_v1 waveform_pack_v1; do
    "$nm" -g --defined-only "$tmp/tgrust.o" | grep -E " T yumi_core_${symbol}$"
done

# An older single-object archive has an established strong anchor, but no
# Yumi bridge exports. A third archive advertises an incompatible version.
cat > "$tmp/old.c" <<'C'
int yumi_test_existing_anchor(void) { return 1; }
C
cat > "$tmp/incompatible.c" <<'C'
#include <stdint.h>
#include <stddef.h>
#include <stdlib.h>
int yumi_test_existing_anchor(void) { return 1; }
uint32_t yumi_core_abi_version(void) { return 2; }
int32_t yumi_core_lrc_parse_v1(const uint8_t *a, size_t b, uint8_t **c, size_t *d) {
    (void)a; (void)b; (void)c; (void)d; abort();
}
void yumi_core_free_bytes_v1(uint8_t *a, size_t b) { (void)a; (void)b; abort(); }
ptrdiff_t yumi_core_music_project_utf16_v1(const uint16_t *a,size_t b,const int32_t *c,
    size_t d,const int32_t *e,const uint8_t *f,const uint16_t *g,size_t h,int32_t i,
    int32_t j,int32_t *k,size_t l) {
    (void)a;(void)b;(void)c;(void)d;(void)e;(void)f;(void)g;(void)h;(void)i;(void)j;(void)k;(void)l;
    abort();
}
C
cat > "$tmp/anchor.c" <<'C'
extern int yumi_test_existing_anchor(void);
int use_existing(void) { return yumi_test_existing_anchor(); }
C
"$cc" -fPIC -c "$tmp/old.c" -o "$tmp/old.o"
"$cc" -fPIC -c "$tmp/incompatible.c" -o "$tmp/incompatible.o"
"$cc" -fPIC -c "$tmp/anchor.c" -o "$tmp/anchor.o"
"$ar" rcD "$tmp/libtgrust-absent.a" "$tmp/old.o"
"$ar" rcD "$tmp/libtgrust-incompatible.a" "$tmp/incompatible.o"
"$cc" -std=c11 -Wall -Wextra -Werror -fPIC \
    -I"$header_root" -I"$header_platform" \
    -c "$jni/yumi-core/bridge/yumi_core_jni.c" -o "$tmp/jni.o"
for mode in present absent incompatible; do
    "$cc" -shared -Wl,--no-undefined -Wl,--version-script="$jni/exports.map" \
        -o "$tmp/libyumi-core-$mode.so" "$tmp/jni.o" "$tmp/anchor.o" \
        "$tmp/libtgrust-$mode.a" -ldl -lpthread -lm
    "$nm" -D --defined-only "$tmp/libyumi-core-$mode.so" | grep ' T Java_org_telegram_ui_music_'
    if "$nm" -D --defined-only "$tmp/libyumi-core-$mode.so" | grep 'yumi_core_'; then
        echo "Unexpected public non-JNI Rust symbol in $mode" >&2
        exit 1
    fi
done

# Exercise malformed C entry lengths/pointers before parsing, actual Rust
# allocation ownership, and output capacity checks without a Java mock.
cat > "$tmp/abi.c" <<'C'
#include <assert.h>
#include <stdio.h>
#include <string.h>
#include "yumi_core_bridge.h"

int use_existing(void);
int main(void) {
    assert(use_existing() == 1);
    assert(yumi_core_abi_version && yumi_core_abi_version() == YUMI_CORE_ABI_VERSION);
    assert(yumi_core_lrc_parse_v1 && yumi_core_free_bytes_v1 && yumi_core_music_project_utf16_v1);
    uint8_t input[] = "[00:01]ok";
    uint8_t bad[] = { 0xc0, 0x80 };
    uint8_t *out = NULL;
    size_t len = 0;
    for (int i = 0; i < 1000; ++i) {
        assert(yumi_core_lrc_parse_v1(input, sizeof(input) - 1, &out, &len) == 0);
        assert(out && len >= 8 && len <= YUMI_CORE_LRC_OUTPUT_MAX && !memcmp(out, "LRC1", 4));
        yumi_core_free_bytes_v1(out, len);
    }
    assert(yumi_core_lrc_parse_v1(NULL, 0, &out, &len) == 0);
    assert(out && len == 8);
    yumi_core_free_bytes_v1(out, len);
    yumi_core_free_bytes_v1(NULL, 0);
    assert(yumi_core_lrc_parse_v1(NULL, 1, &out, &len) == -1 && !out && !len);
    assert(yumi_core_lrc_parse_v1(bad, sizeof(bad), &out, &len) == -1 && !out && !len);
    assert(yumi_core_lrc_parse_v1(input, YUMI_CORE_LRC_INPUT_MAX + 1, &out, &len) == -1 && !out && !len);
    assert(yumi_core_lrc_parse_v1(input, sizeof(input), NULL, &len) == -1);
    int32_t offsets[] = {0, 1, 3}, groups[] = {0, 0}, results[4] = {0};
    uint8_t flags[] = {1, 0};
    uint16_t text[] = {'a', 'b', 'a'}, query[] = {'a'};
    ptrdiff_t n = yumi_core_music_project_utf16_v1(text,3,offsets,2,groups,flags,query,1,0,-1,results,4);
    assert(n == 4 && results[0] == 0 && results[1] == 0 && results[2] == 1 && results[3] == 0);
    n = yumi_core_music_project_utf16_v1(text,3,offsets,2,groups,flags,query,1,0,-1,results,3);
    assert(n == -1);
    offsets[2] = 4;
    n = yumi_core_music_project_utf16_v1(text,3,offsets,2,groups,flags,query,1,0,-1,results,4);
    assert(n == -1);
    assert(yumi_core_music_project_utf16_v1(NULL,1,offsets,2,groups,flags,query,1,0,-1,results,4) == -1);
    offsets[0] = 0;
    assert(yumi_core_music_project_utf16_v1(NULL,0,offsets,0,NULL,NULL,NULL,0,0,-1,NULL,0) == 0);
    puts("PASS 2014 actual C ABI allocation, bounds and projection assertions");
    return 0;
}
C
"$cc" -std=c11 -Wall -Wextra -Werror -I"$jni/yumi-core/include" \
    "$tmp/abi.c" "$tmp/anchor.o" "$tmp/libtgrust-present.a" -ldl -lpthread -lm -o "$tmp/abi"
"$tmp/abi"

"$rustc" --edition=2024 -O "$root/Tools/rust-migration/lrc_wire_oracle.rs" -o "$tmp/lrc-wire-oracle"
"$javac" -source 17 -target 17 -d "$tmp/classes" \
    "$music/LrcParser.java" "$music/MusicLibraryFilter.java" \
    "$tests/LrcRustDifferentialTest.java" "$tests/MusicLibraryRustParityTest.java"
for mode in present absent incompatible; do
    expected=absent
    [[ "$mode" == present ]] && expected=present
    "$java" -Xcheck:jni -cp "$tmp/classes" org.telegram.ui.music.LrcRustDifferentialTest \
        "$tmp/lrc-wire-oracle" "$tmp/libyumi-core-$mode.so" "$expected"
    if [[ "$mode" == present ]]; then
        "$java" -Xcheck:jni -cp "$tmp/classes" org.telegram.ui.music.MusicLibraryRustParityTest \
            "$tmp/libyumi-core-$mode.so"
    else
        "$java" -Xcheck:jni -cp "$tmp/classes" org.telegram.ui.music.MusicLibraryRustParityTest \
            "$tmp/libyumi-core-$mode.so" --absent
    fi
done
