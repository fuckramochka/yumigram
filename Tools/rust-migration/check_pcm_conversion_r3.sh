#!/usr/bin/env bash
# Exact R2 Java source oracle and R3 production Java/C/Rust implementation.
# Host only: no full Android build, real codec playback, or device speed claim.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
base=${PCM_R2_REV:-3cd4c4edebdcf3bc031dbede33427eef1882e524}
base=$(git -C "$root" rev-parse "$base^{commit}")
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
rustc=${RUSTC:-rustc}; cargo=${CARGO:-cargo}; javac=${JAVAC:-javac}; java=${JAVA:-java}
cc=${CC:-cc}; ld=${LD:-ld}; objcopy=${OBJCOPY:-objcopy}; ar=${AR:-ar}; nm=${NM:-nm}
header_root=${JNI_INCLUDE_ROOT:-${JAVA_HOME:-}/include}
header_platform=${JNI_INCLUDE_PLATFORM:-$header_root/linux}
[[ -f "$header_root/jni.h" && -f "$header_platform/jni_md.h" ]] || {
    echo "Set JNI_INCLUDE_ROOT and JNI_INCLUDE_PLATFORM to real OpenJDK JNI headers" >&2; exit 1; }
jni=TMessagesProj/jni
video=TMessagesProj/src/main/java/org/telegram/messenger/video
pin=$(sed -n 's/^channel = "\(.*\)"$/\1/p' "$root/$jni/rust-bundle/rust-toolchain.toml")
[[ $("$rustc" --version | cut -d' ' -f2) == "$pin" ]]
echo "Exact R2 oracle: $base; pinned compiler Rust $pin"
# Bind the candidate files to one immutable snapshot before building.
candidate="$tmp/candidate"
candidate_paths=( "$jni/yumi-core/src/pcm_convert.rs" "$jni/yumi-core/bridge/pcm_conversion_jni.c"
    "$jni/yumi-core/include/pcm_conversion_bridge.h" "$video/AudioBufferConverter.java"
    "$video/PcmConversionNative.java" "Tools/player-tests/PcmConversionRustTest.java" )
for p in "${candidate_paths[@]}"; do mkdir -p "$candidate/$(dirname "$p")"; cp "$root/$p" "$candidate/$p"; done
mkdir -p "$candidate/$jni/yumi-core/include"
git -C "$root" show "$base:$jni/yumi-core/include/yumi_core_bridge.h" > "$candidate/$jni/yumi-core/include/yumi_core_bridge.h"
cp "$root/$jni/exports.map" "$candidate/$jni/exports.map"
(cd "$candidate"; sha256sum "${candidate_paths[@]}")
# Work in a private snapshot so concurrent changes cannot alter compiled inputs.
for mode in old-v1 present; do
    dst="$tmp/$mode"; mkdir -p "$dst/bundle/src"
    mapfile -t paths < <(git -C "$root" ls-tree -r --name-only "$base" "$jni/yumi-core" "$jni/rust-bundle/src/yumi_bridge.rs")
    if [[ $mode == present ]]; then
        paths+=("$jni/yumi-core/src/pcm_convert.rs")
    fi
    for p in "${paths[@]}"; do
        mkdir -p "$dst/$(dirname "$p")"
        if [[ $p == "$jni/yumi-core/src/pcm_convert.rs" ]]; then cp "$candidate/$p" "$dst/$p"; else git -C "$root" show "$base:$p" > "$dst/$p"; fi
    done
    # Present differs from exact R2 only by the production PCM module and its
    # module declaration. This isolates an independent R3 slice from other in-
    # progress R3 kernels; the complete aggregate is a separate integration gate.
    if [[ $mode == present ]] && ! grep -Eq '^pub mod pcm_convert;' "$dst/$jni/yumi-core/src/lib.rs"; then
        echo 'pub mod pcm_convert;' >> "$dst/$jni/yumi-core/src/lib.rs"
        echo "Added PCM only to the exact R2 host snapshot."
    fi
    cat > "$dst/bundle/Cargo.toml" <<TOML
[package]
name="pcm-host"
version="0.1.0"
edition="2024"
[lib]
crate-type=["staticlib"]
[dependencies]
yumi-core={path="$dst/$jni/yumi-core"}
[profile.release]
opt-level=3
codegen-units=1
lto="fat"
panic="abort"
TOML
    cat > "$dst/bundle/src/lib.rs" <<RUST
extern crate yumi_core;
#[path="$dst/$jni/rust-bundle/src/yumi_bridge.rs"]
mod yumi_bridge;
#[unsafe(no_mangle)] pub extern "C" fn yumi_pcm_test_anchor()->i32 {1}
RUST
    CARGO_TARGET_DIR="$dst/target" "$cargo" generate-lockfile --offline --manifest-path "$dst/bundle/Cargo.toml"
    CARGO_TARGET_DIR="$dst/target" "$cargo" build --offline --locked --release --manifest-path "$dst/bundle/Cargo.toml"
    "$ld" -r --whole-archive "$dst/target/release/libpcm_host.a" -o "$dst/aggregate.o"
    "$objcopy" --wildcard --keep-global-symbol='yumi_core_*' --keep-global-symbol='yumi_pcm_test_anchor' "$dst/aggregate.o"
    "$ar" rcD "$tmp/$mode.a" "$dst/aggregate.o"
    "$nm" -g --defined-only "$dst/aggregate.o" > "$dst/symbols.txt"
    grep -Eq ' T yumi_core_abi_version$' "$dst/symbols.txt"
    if [[ $mode == present ]]; then
        grep -Eq ' T yumi_core_pcm_convert_v1$' "$dst/symbols.txt"
    elif grep -q yumi_core_pcm_convert_v1 "$dst/symbols.txt"; then
        echo "Unexpected PCM symbol in exact R2 archive" >&2; exit 1
    fi
done
cat > "$tmp/anchor.c" <<'C'
extern int yumi_pcm_test_anchor(void);
int use_pcm_test_anchor(void) { return yumi_pcm_test_anchor(); }
C
cat > "$tmp/absent.c" <<'C'
int yumi_pcm_test_anchor(void){return 1;}
C
cat > "$tmp/mismatch.c" <<'C'
#include <stdint.h>
#include <stddef.h>
#include <stdlib.h>
int yumi_pcm_test_anchor(void){return 1;}
uint32_t yumi_core_abi_version(void){return 2;}
int32_t yumi_core_pcm_convert_v1(const int16_t *input,size_t input_len,uint8_t swap,uint32_t ir,uint32_t ic,
        int16_t *out,size_t out_len,uint32_t or,uint32_t oc){
    (void)input;(void)input_len;(void)swap;(void)ir;(void)ic;(void)out;(void)out_len;(void)or;(void)oc;abort();
}
C
for name in anchor absent mismatch; do "$cc" -fPIC -O3 -Wall -Wextra -Werror -c "$tmp/$name.c" -o "$tmp/$name.o"; done
for mode in absent mismatch; do "$ar" rcD "$tmp/$mode.a" "$tmp/$mode.o"; done
"$cc" -std=c11 -fPIC -O3 -Wall -Wextra -Werror -I"$header_root" -I"$header_platform" \
    -c "$candidate/$jni/yumi-core/bridge/pcm_conversion_jni.c" -o "$tmp/jni.o"
for mode in present old-v1 absent mismatch; do
    "$cc" -shared -Wl,--no-undefined -Wl,--version-script="$candidate/$jni/exports.map" \
        -o "$tmp/$mode.so" "$tmp/jni.o" "$tmp/anchor.o" "$tmp/$mode.a" -ldl -lpthread -lm
    "$nm" -D --defined-only "$tmp/$mode.so" > "$tmp/$mode-public.txt"
    grep -Eq ' T Java_org_telegram_messenger_video_PcmConversionNative_nativeAvailable$' "$tmp/$mode-public.txt"
    grep -Eq ' T Java_org_telegram_messenger_video_PcmConversionNative_nativeConvert$' "$tmp/$mode-public.txt"
    if grep -q yumi_core_ "$tmp/$mode-public.txt"; then echo "PCM internal ABI leaked" >&2; exit 1; fi
done
src="$tmp/java"; pkg="$src/org/telegram/messenger/video"; mkdir -p "$pkg" "$src/android/util" "$src/androidx/annotation"
printf 'package android.util; public final class Log {}\n' > "$src/android/util/Log.java"
printf 'package androidx.annotation; public @interface NonNull {}\n' > "$src/androidx/annotation/NonNull.java"
# Oracle differs only in the class/constructor name for same-JVM comparisons.
git -C "$root" show "$base:$video/AudioBufferConverter.java" | sed 's/AudioBufferConverter/AudioBufferConverterLegacy/g' > "$pkg/AudioBufferConverterLegacy.java"
mapfile -t classes < <(git -C "$root" ls-tree -r --name-only "$base" "$video/remix" "$video/resample")
for p in "${classes[@]}"; do f="$pkg/${p#"$video/"}"; mkdir -p "$(dirname "$f")"; git -C "$root" show "$base:$p" > "$f"; done
cp "$candidate/$video/AudioBufferConverter.java" "$candidate/$video/PcmConversionNative.java" "$candidate/Tools/player-tests/PcmConversionRustTest.java" "$pkg/"
for flag in false true; do
    echo "package org.telegram.messenger; public final class BuildConfig { public static final boolean YUMI_CORE_QA_EXPERIMENT=$flag; }" > "$src/org/telegram/messenger/BuildConfig.java"
    mkdir -p "$tmp/classes-$flag"
    mapfile -t java_files < <(find "$src" -name '*.java' | sort)
    "$javac" --release 17 -d "$tmp/classes-$flag" "${java_files[@]}"
done
"$rustc" --edition=2024 --test "$candidate/$jni/yumi-core/src/pcm_convert.rs" -o "$tmp/pcm-unit"
"$tmp/pcm-unit"
for mode in present old-v1 absent mismatch; do
    "$java" -Xcheck:jni -Xmx768m -XX:MaxDirectMemorySize=768m -cp "$tmp/classes-true" \
        org.telegram.messenger.video.PcmConversionRustTest "$tmp/$mode.so" "$mode" default-on
done
"$java" -Xcheck:jni -Xmx768m -XX:MaxDirectMemorySize=768m -cp "$tmp/classes-true" \
    org.telegram.messenger.video.PcmConversionRustTest - no-jni default-on
"$java" -Xcheck:jni -Xmx768m -XX:MaxDirectMemorySize=768m -cp "$tmp/classes-false" \
    org.telegram.messenger.video.PcmConversionRustTest "$tmp/present.so" present default-off
if [[ ${PCM_BENCHMARK:-true} == true ]]; then
    "$java" -Xms768m -Xmx768m -XX:MaxDirectMemorySize=768m -cp "$tmp/classes-true" \
        org.telegram.messenger.video.PcmConversionRustTest "$tmp/present.so" present benchmark
fi

# Optional independent Android ELF qualification with the official pinned NDK.
# Uses actual production-style fat-LTO aggregate and C JNI, not full tgrust/APK.
if [[ -n ${PCM_NDK_ROOT:-} ]]; then
    ndk=$(realpath "$PCM_NDK_ROOT")
    grep -Eq '^Pkg.Revision = 27.2.12479018$' "$ndk/source.properties"
    bin="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
    # A scoped ELF uses synthetic JNI lifecycle entry points as the existing
    # strong archive reference; the real app provides its own JNI_OnLoad.
    cat > "$tmp/android-anchor.c" <<'C'
#include <jni.h>
extern int yumi_pcm_test_anchor(void);
JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void* reserved) {
    (void)vm; (void)reserved; return yumi_pcm_test_anchor() == 1 ? JNI_VERSION_1_6 : JNI_ERR;
}
JNIEXPORT void JNICALL JNI_OnUnload(JavaVM* vm, void* reserved) { (void)vm; (void)reserved; }
C
    for pair in 'aarch64-linux-android:aarch64-linux-android' 'armv7-linux-androideabi:armv7a-linux-androideabi' 'i686-linux-android:i686-linux-android' 'x86_64-linux-android:x86_64-linux-android'; do
        target=${pair%:*}; triple=${pair#*:}; clang="$bin/$triple"21-clang; dir="$tmp/ndk-$target"; mkdir -p "$dir"
        CARGO_TARGET_DIR="$tmp/ndk-target" "$cargo" build --offline --locked --release --target "$target" --manifest-path "$tmp/present/bundle/Cargo.toml"
        "$bin/ld.lld" -r --whole-archive "$tmp/ndk-target/$target/release/libpcm_host.a" --no-whole-archive -o "$dir/aggregate.o"
        "$bin/llvm-objcopy" --wildcard --keep-global-symbol='yumi_core_*' --keep-global-symbol='yumi_pcm_test_anchor' "$dir/aggregate.o"
        "$bin/llvm-nm" --extern-only --defined-only "$dir/aggregate.o" > "$dir/prelinked-symbols.txt"
        grep -Eq ' T yumi_core_pcm_convert_v1$' "$dir/prelinked-symbols.txt"
        "$bin/llvm-ar" rcD "$dir/present.a" "$dir/aggregate.o"
        "$clang" -fPIC -O3 -Wall -Wextra -Werror -c "$tmp/android-anchor.c" -o "$dir/anchor.o"
        for name in absent mismatch; do "$clang" -fPIC -O3 -Wall -Wextra -Werror -c "$tmp/$name.c" -o "$dir/$name.o"; done
        for mode in absent mismatch; do "$bin/llvm-ar" rcD "$dir/$mode.a" "$dir/$mode.o"; done
        "$clang" -std=c11 -fPIC -O3 -Wall -Wextra -Werror -flto=full -ffast-math -fvisibility=hidden -ffunction-sections -fdata-sections \
            -c "$candidate/$jni/yumi-core/bridge/pcm_conversion_jni.c" -o "$dir/jni.o"
        for mode in present absent mismatch; do
            result="$dir/$mode.so"
            "$clang" -shared -flto=full -Wl,--no-undefined -Wl,--gc-sections -Wl,--version-script="$candidate/$jni/exports.map" \
                -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384 -o "$result" "$dir/jni.o" "$dir/anchor.o" "$dir/$mode.a" -ldl -lm -llog
            "$bin/llvm-readelf" --file-header --program-headers --symbols --dyn-syms --wide "$result" > "$dir/$mode-elf.txt"
            python3 - "$dir/$mode-elf.txt" "$target" "$mode" <<'PYTHON'
import re,sys
text=open(sys.argv[1]).read(); target,mode=sys.argv[2:]
assert re.search(r"(?m)^\s*Type:\s*DYN\b",text),"not a shared ELF"
expected={"aarch64-linux-android":"AArch64","armv7-linux-androideabi":"ARM","i686-linux-android":"Intel 80386","x86_64-linux-android":"Advanced Micro Devices X86-64"}
assert re.search(r"(?m)^\s*Machine:\s*(.+)$",text).group(1).strip()==expected[target]
loads=[]
for line in text.splitlines():
    if re.match(r"\s*LOAD\s+",line):
        fields=line.split(); offset,vaddr,align=int(fields[1],16),int(fields[2],16),int(fields[-1],16)
        assert align>=16384 and offset%16384==vaddr%16384,line; loads.append(align)
assert loads
# Dynamic symbols are listed first by llvm-readelf; inspect exact exports.
dyn=text.split("Symbol table '.dynsym'",1)[1].split("Symbol table '.symtab'",1)[0]
for name in ('nativeAvailable','nativeConvert'):
    assert 'Java_org_telegram_messenger_video_PcmConversionNative_'+name in dyn
if mode=='absent':
    for name in ('yumi_core_abi_version','yumi_core_pcm_convert_v1'):
        assert any(name in line and 'WEAK' in line and 'UND' in line for line in dyn.splitlines()),name
else:
    assert 'yumi_core_pcm_convert_v1' not in dyn,"unexpected public PCM ABI"
print(f"PASS Android API21 PCM scoped shared ELF {target} {mode}; {len(loads)} LOAD align >=16KiB")
PYTHON
        done
    done
fi
