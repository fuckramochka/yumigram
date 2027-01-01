#!/usr/bin/env bash
# Exact R3 Java path/scene oracle with R4 actual production JNI and Rust parser.
# SVG XML gate, file owner, Android Path renderer remain unmodified.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
base=${SVG_BASE_REV:-a36da553abe3087e643c62824c9af9ecae7902dd}
base=$(git -C "$root" rev-parse "$base^{commit}")
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
rustc=${RUSTC:-rustc}; cargo=${CARGO:-cargo}; javac=${JAVAC:-javac}; java=${JAVA:-java}
cc=${CC:-cc}; ld=${LD:-ld}; objcopy=${OBJCOPY:-objcopy}; ar=${AR:-ar}; nm=${NM:-nm}
header_root=${JNI_INCLUDE_ROOT:-${JAVA_HOME:-}/include}; header_platform=${JNI_INCLUDE_PLATFORM:-$header_root/linux}
[[ -f "$header_root/jni.h" && -f "$header_platform/jni_md.h" ]] || { echo "Set actual OpenJDK JNI headers" >&2; exit 1; }
jni=TMessagesProj/jni; svg=TMessagesProj/src/main/java/org/telegram/messenger/yumigram/media
pin=$(sed -n 's/^channel = "\(.*\)"$/\1/p' "$root/$jni/rust-bundle/rust-toolchain.toml")
[[ $("$rustc" --version | cut -d' ' -f2) == "$pin" ]]
echo "Exact R3 SVG oracle: $base; pinned Rust $pin"
candidate="$tmp/candidate"
paths=( "$jni/yumi-core/src/svg_path.rs" "$jni/yumi-core/bridge/svg_path_jni.c" "$jni/yumi-core/include/svg_path_bridge.h"
        "$svg/StaticSvgPath.java" "$svg/StaticSvgPathNative.java" "Tools/svg-tests/StaticSvgRustParityTest.java" )
for p in "${paths[@]}"; do mkdir -p "$candidate/$(dirname "$p")"; cp "$root/$p" "$candidate/$p"; done
git -C "$root" show "$base:$jni/yumi-core/include/yumi_core_bridge.h" > "$candidate/$jni/yumi-core/include/yumi_core_bridge.h"
git -C "$root" show "$base:$jni/exports.map" > "$candidate/$jni/exports.map"
(cd "$candidate"; sha256sum "${paths[@]}")
# Actual R3 existing pure bridge modules, with only this R4 candidate added to
# the present snapshot. Keep sibling unfinished R4 work out of this proof.
modules=(yumi_bridge yumi_artwork_bridge emoji_bridge yumi_yumior_bridge)
for mode in old-v1 present; do
    dst="$tmp/$mode"; mkdir -p "$dst/bundle/src"
    mapfile -t files < <(git -C "$root" ls-tree -r --name-only "$base" "$jni/yumi-core")
    for m in "${modules[@]}"; do files+=("$jni/rust-bundle/src/$m.rs"); done
    for p in "${files[@]}"; do mkdir -p "$dst/$(dirname "$p")"; git -C "$root" show "$base:$p" > "$dst/$p"; done
    if [[ $mode == present ]]; then cp "$candidate/$jni/yumi-core/src/svg_path.rs" "$dst/$jni/yumi-core/src/svg_path.rs"; echo 'pub mod svg_path;' >> "$dst/$jni/yumi-core/src/lib.rs"; fi
    cat > "$dst/bundle/Cargo.toml" <<TOML
[package]
name="svg-host"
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
    { echo 'extern crate yumi_core;'; for m in "${modules[@]}"; do echo "#[path=\"$dst/$jni/rust-bundle/src/$m.rs\"] mod $m;"; done; echo '#[unsafe(no_mangle)] pub extern "C" fn yumi_svg_test_anchor()->i32 {1}'; } > "$dst/bundle/src/lib.rs"
    CARGO_TARGET_DIR="$dst/target" "$cargo" generate-lockfile --offline --manifest-path "$dst/bundle/Cargo.toml"
    CARGO_TARGET_DIR="$dst/target" "$cargo" build --offline --locked --release --manifest-path "$dst/bundle/Cargo.toml"
    "$ld" -r --whole-archive "$dst/target/release/libsvg_host.a" -o "$dst/aggregate.o"
    "$objcopy" --wildcard --keep-global-symbol='yumi_core_*' --keep-global-symbol='yumi_svg_test_anchor' "$dst/aggregate.o"
    "$ar" rcD "$tmp/$mode.a" "$dst/aggregate.o"
    "$nm" -g --defined-only "$dst/aggregate.o" > "$dst/symbols.txt"
    grep -Eq ' T yumi_core_abi_version$' "$dst/symbols.txt"
    if [[ $mode == present ]]; then grep -Eq ' T yumi_core_svg_path_v1$' "$dst/symbols.txt"
    elif grep -q yumi_core_svg_path_v1 "$dst/symbols.txt"; then echo "Unexpected SVG symbol in base archive" >&2; exit 1; fi
done
cat > "$tmp/anchor.c" <<'C'
extern int yumi_svg_test_anchor(void);
int use_svg_test_anchor(void) { return yumi_svg_test_anchor(); }
C
cat > "$tmp/absent.c" <<'C'
int yumi_svg_test_anchor(void){return 1;}
C
cat > "$tmp/mismatch.c" <<'C'
#include <stdint.h>
#include <stddef.h>
#include <stdlib.h>
int yumi_svg_test_anchor(void){return 1;}
uint32_t yumi_core_abi_version(void){return 2;}
int32_t yumi_core_svg_path_v1(const uint16_t* in,size_t n,int32_t* out,size_t m){(void)in;(void)n;(void)out;(void)m;abort();}
C
for name in anchor absent mismatch; do "$cc" -fPIC -O3 -Wall -Wextra -Werror -c "$tmp/$name.c" -o "$tmp/$name.o"; done
for mode in absent mismatch; do "$ar" rcD "$tmp/$mode.a" "$tmp/$mode.o"; done
"$cc" -std=c11 -fPIC -O3 -Wall -Wextra -Werror -I"$header_root" -I"$header_platform" \
    -c "$candidate/$jni/yumi-core/bridge/svg_path_jni.c" -o "$tmp/jni.o"
for mode in present old-v1 absent mismatch; do
    "$cc" -shared -Wl,--no-undefined -Wl,--version-script="$candidate/$jni/exports.map" \
        -o "$tmp/$mode.so" "$tmp/jni.o" "$tmp/anchor.o" "$tmp/$mode.a" -ldl -lpthread -lm
    "$nm" -D --defined-only "$tmp/$mode.so" > "$tmp/$mode-public.txt"
    grep -Eq ' T Java_org_telegram_messenger_yumigram_media_StaticSvgPathNative_nativeRead$' "$tmp/$mode-public.txt"
    if grep -q yumi_core_ "$tmp/$mode-public.txt"; then echo "Internal ABI leaked" >&2; exit 1; fi
done
src="$tmp/java"; pkg="$src/org/telegram/messenger/yumigram/media"; mkdir -p "$pkg"
# Actual prior Java classes, renamed only for side-by-side tests. Same original
# SAX gate is shared and the original DOM owner is also compiled unmodified.
git -C "$root" show "$base:$svg/StaticSvgPath.java" | sed 's/StaticSvgPath/StaticSvgPathLegacy/g' > "$pkg/StaticSvgPathLegacy.java"
git -C "$root" show "$base:$svg/StaticSvgGate.java" > "$pkg/StaticSvgGate.java"
git -C "$root" show "$base:$svg/StaticSvgPrimitives.java" > "$pkg/StaticSvgPrimitives.java"
sed 's/StaticSvgPrimitives/StaticSvgPrimitivesLegacy/g;s/StaticSvgPath/StaticSvgPathLegacy/g' "$pkg/StaticSvgPrimitives.java" > "$pkg/StaticSvgPrimitivesLegacy.java"
cp "$candidate/$svg/StaticSvgPath.java" "$candidate/$svg/StaticSvgPathNative.java" "$candidate/Tools/svg-tests/StaticSvgRustParityTest.java" "$pkg/"
# Verify the actual candidate legacy method equals the exact baseline body
# (not counting the explicitly inserted selector wrapper/import).
python3 - "$pkg/StaticSvgPathLegacy.java" "$pkg/StaticSvgPath.java" <<'PY'
import sys
old=open(sys.argv[1]).read().replace('StaticSvgPathLegacy','StaticSvgPath')
new=open(sys.argv[2]).read()
body=old[old.index('        if (points.length()==0'):]
assert new[new.index('        if (points.length()==0'):]==body,"legacy path source changed"
PY
for flag in false true; do
    echo "package org.telegram.messenger; public final class BuildConfig { public static final boolean YUMI_CORE_QA_EXPERIMENT=$flag; }" > "$src/org/telegram/messenger/BuildConfig.java"
    mkdir -p "$tmp/classes-$flag"; mapfile -t java_files < <(find "$src" -name '*.java' | sort)
    "$javac" --release 17 -d "$tmp/classes-$flag" "${java_files[@]}"
done
"$rustc" --edition=2024 --test "$candidate/$jni/yumi-core/src/svg_path.rs" -o "$tmp/svg-unit"; "$tmp/svg-unit"
"$java" -Xcheck:jni -Xmx768m -cp "$tmp/classes-true" org.telegram.messenger.yumigram.media.StaticSvgRustParityTest "$tmp/present.so" present full
for mode in old-v1 absent mismatch; do
    "$java" -Xcheck:jni -Xmx768m -cp "$tmp/classes-true" org.telegram.messenger.yumigram.media.StaticSvgRustParityTest "$tmp/$mode.so" "$mode" quick
done
"$java" -Xcheck:jni -Xmx768m -cp "$tmp/classes-true" org.telegram.messenger.yumigram.media.StaticSvgRustParityTest - no-jni quick
"$java" -Xcheck:jni -Xmx768m -cp "$tmp/classes-false" org.telegram.messenger.yumigram.media.StaticSvgRustParityTest "$tmp/present.so" present quick
if [[ ${SVG_BENCHMARK:-true} == true ]]; then
    "$java" -Xms768m -Xmx768m -cp "$tmp/classes-true" org.telegram.messenger.yumigram.media.StaticSvgRustParityTest "$tmp/present.so" present bench
fi

# Optional independent Android ELF qualification with the official pinned NDK.
# Uses actual production-style fat-LTO aggregate and C JNI, not full tgrust/APK.
if [[ -n ${SVG_NDK_ROOT:-} ]]; then
    ndk=$(realpath "$SVG_NDK_ROOT")
    grep -Eq '^Pkg.Revision = 27.2.12479018$' "$ndk/source.properties"
    bin="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
    # A scoped ELF uses synthetic JNI lifecycle entry points as the existing
    # strong archive reference; the real app provides its own JNI_OnLoad.
    cat > "$tmp/android-anchor.c" <<'C'
#include <jni.h>
extern int yumi_svg_test_anchor(void);
JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void* reserved) {
    (void)vm; (void)reserved; return yumi_svg_test_anchor() == 1 ? JNI_VERSION_1_6 : JNI_ERR;
}
JNIEXPORT void JNICALL JNI_OnUnload(JavaVM* vm, void* reserved) { (void)vm; (void)reserved; }
C
    for pair in 'aarch64-linux-android:aarch64-linux-android' 'armv7-linux-androideabi:armv7a-linux-androideabi' 'i686-linux-android:i686-linux-android' 'x86_64-linux-android:x86_64-linux-android'; do
        target=${pair%:*}; triple=${pair#*:}; clang="$bin/$triple"21-clang; dir="$tmp/ndk-$target"; mkdir -p "$dir"
        CARGO_TARGET_DIR="$tmp/ndk-target" "$cargo" build --offline --locked --release --target "$target" --manifest-path "$tmp/present/bundle/Cargo.toml"
        "$bin/ld.lld" -r --whole-archive "$tmp/ndk-target/$target/release/libsvg_host.a" --no-whole-archive -o "$dir/aggregate.o"
        "$bin/llvm-objcopy" --wildcard --keep-global-symbol='yumi_core_*' --keep-global-symbol='yumi_svg_test_anchor' "$dir/aggregate.o"
        "$bin/llvm-nm" --extern-only --defined-only "$dir/aggregate.o" > "$dir/prelinked-symbols.txt"
        grep -Eq ' T yumi_core_svg_path_v1$' "$dir/prelinked-symbols.txt"
        "$bin/llvm-ar" rcD "$dir/present.a" "$dir/aggregate.o"
        "$clang" -fPIC -O3 -Wall -Wextra -Werror -c "$tmp/android-anchor.c" -o "$dir/anchor.o"
        for name in absent mismatch; do "$clang" -fPIC -O3 -Wall -Wextra -Werror -c "$tmp/$name.c" -o "$dir/$name.o"; done
        for mode in absent mismatch; do "$bin/llvm-ar" rcD "$dir/$mode.a" "$dir/$mode.o"; done
        "$clang" -std=c11 -fPIC -O3 -Wall -Wextra -Werror -flto=full -ffast-math -fvisibility=hidden -ffunction-sections -fdata-sections \
            -c "$candidate/$jni/yumi-core/bridge/svg_path_jni.c" -o "$dir/jni.o"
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
assert 'Java_org_telegram_messenger_yumigram_media_StaticSvgPathNative_nativeRead' in dyn
if mode=='absent':
    for name in ('yumi_core_abi_version','yumi_core_svg_path_v1'):
        assert any(name in line and 'WEAK' in line and 'UND' in line for line in dyn.splitlines()),name
else:
    assert 'yumi_core_svg_path_v1' not in dyn,"unexpected public SVG ABI"
print(f"PASS Android API21 SVG scoped shared ELF {target} {mode}; {len(loads)} LOAD align >=16KiB")
PYTHON
        done
    done
fi
