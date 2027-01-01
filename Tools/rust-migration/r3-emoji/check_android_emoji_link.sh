#!/usr/bin/env bash
# Isolated actual C JNI + Rust emoji ABI, with production export map and
# aggregate-style prelink, not complete libtmessages/Android runtime.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
root=$(cd "$here/../../.." && pwd)
native="$root/TMessagesProj/jni"
ndk=${ANDROID_NDK_HOME:-"$root/../Yumigram-Rust-NDK/android-ndk-r27c"}
bin="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
export PATH="$root/../Yumigram-Rust-Toolchain/bin:$PATH"
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
cat > "$tmp/probe.c" <<'C'
#include <jni.h>
extern int yumi_emoji_existing_anchor(void);
JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm,void *r) {
    (void)vm;(void)r;
    return yumi_emoji_existing_anchor()==1 ? JNI_VERSION_1_6 : JNI_ERR;
}
JNIEXPORT void JNICALL JNI_OnUnload(JavaVM *vm,void *p) {(void)vm;(void)p;}
C
cat > "$tmp/anchor.c" <<'C'
int yumi_emoji_existing_anchor(void) {return 1;}
C
cat > "$tmp/present.rs" <<RUST
#[path="$native/yumi-core/src/emoji.rs"] pub mod emoji;
extern crate self as yumi_core;
#[path="$native/rust-bundle/src/emoji_bridge.rs"] mod emoji_bridge;
#[unsafe(no_mangle)]
pub extern "C" fn yumi_core_abi_version()->u32{1}
RUST
cat > "$tmp/mismatch.c" <<'C'
#include <stddef.h>
#include <stdint.h>
#include <stdlib.h>
uint32_t yumi_core_abi_version(void){return 2;}
ptrdiff_t yumi_core_emoji_parse_utf16_v1(const uint16_t*a,size_t b,const uint16_t*c,size_t d,int32_t e,int32_t f,int32_t*g,size_t h){
(void)a;(void)b;(void)c;(void)d;(void)e;(void)f;(void)g;(void)h;abort();
}
C
cat > "$tmp/no-capability.c" <<'C'
#include <stdint.h>
uint32_t yumi_core_abi_version(void){return 1;}
C
echo "Rust $(rustc --version)"
cat "$ndk/source.properties"
for abi in arm64-v8a armeabi-v7a x86 x86_64; do
    case "$abi" in
        arm64-v8a) target=aarch64-linux-android; triple=aarch64-linux-android; machine=AArch64;;
        armeabi-v7a) target=armv7-linux-androideabi; triple=armv7a-linux-androideabi; machine=ARM;;
        x86) target=i686-linux-android; triple=i686-linux-android; machine='Intel 80386';;
        x86_64) target=x86_64-linux-android; triple=x86_64-linux-android; machine='Advanced Micro Devices X86-64';;
    esac
    d="$tmp/$abi";mkdir -p "$d"
    clang="$bin/$triple"24-clang
    rustc --edition=2024 --crate-type staticlib -O -C panic=abort -C codegen-units=1 -C lto=fat --target "$target" "$tmp/present.rs" -o "$d/rust.a"
    "$clang" -std=c11 -fPIC -O3 -flto=full -ffunction-sections -fdata-sections -fvisibility=hidden -Wall -Wextra -Werror \
        -c "$native/yumi-core/bridge/yumi_emoji_jni.c" -o "$d/jni.o"
    "$clang" -std=c11 -fPIC -O3 -flto=full -Wall -Wextra -Werror -c "$tmp/probe.c" -o "$d/probe.o"
    "$clang" -fPIC -O2 -c "$tmp/anchor.c" -o "$d/anchor.o"
    "$clang" -fPIC -O2 -c "$tmp/mismatch.c" -o "$d/mismatch.o"
    "$clang" -fPIC -O2 -c "$tmp/no-capability.c" -o "$d/no-capability.o"
    "$bin/ld.lld" -r --whole-archive "$d/rust.a" --no-whole-archive "$d/anchor.o" -o "$d/present.o"
    "$bin/llvm-objcopy" --wildcard --keep-global-symbol='yumi_core_*' --keep-global-symbol='yumi_emoji_existing_anchor' "$d/present.o"
    "$bin/llvm-ar" rcD "$d/present.a" "$d/present.o"
    "$bin/llvm-ar" rcD "$d/absent.a" "$d/anchor.o"
    # Strong anchor and optional ABI providers must occupy the same archive
    # member, as in the prelinked actual aggregate.
    for mode in mismatch no-capability; do
        "$bin/ld.lld" -r "$d/anchor.o" "$d/$mode.o" -o "$d/$mode-prelinked.o"
        "$bin/llvm-ar" rcD "$d/$mode.a" "$d/$mode-prelinked.o"
    done
    for mode in present absent mismatch no-capability; do
        so="$d/$mode.so"
        "$clang" -shared -flto=full -Wl,--no-undefined -Wl,--gc-sections -Wl,--version-script="$native/exports.map" \
            -Wl,-z,max-page-size=16384 -Wl,-z,common-page-size=16384 -o "$so" "$d/jni.o" "$d/probe.o" "$d/$mode.a" -ldl -lm -llog
        "$bin/llvm-readelf" -h -l -s --dyn-syms --wide "$so" > "$d/$mode.txt"
        python3 - "$d/$mode.txt" "$machine" "$mode" "$abi" "$so" <<'PY'
import hashlib,pathlib,re,sys
receipt,machine,mode,abi,so=sys.argv[1:]
data=pathlib.Path(receipt).read_text()
assert re.search(r"(?m)^\s*Machine:\s*(.+)$",data).group(1).strip()==machine
loads=[line.split() for line in data.splitlines() if re.match(r"\s*LOAD\s+",line)]
assert loads and all(int(row[-1],16)>=16384 and int(row[1],16)%16384==int(row[2],16)%16384 for row in loads)
tables={}; cur=None
for line in data.splitlines():
    m=re.match(r"Symbol table '(\.\w+)' contains",line)
    if m:cur=m.group(1);tables[cur]={};continue
    f=line.split()
    if cur and len(f)>=8 and re.fullmatch(r"\d+:",f[0]):tables[cur][f[7].split("@")[0]]=f[3:7]
dyn=tables[".dynsym"];sym=tables[".symtab"]
j="Java_org_telegram_messenger_EmojiRustBridge_parseNative"
r="yumi_core_emoji_parse_utf16_v1"
assert j in dyn and dyn[j][3]!="UND"
if mode in ("present","mismatch"):
    assert r in sym and sym[r][3]!="UND" and r not in dyn
else:
    assert r in dyn and dyn[r][1]=="WEAK" and dyn[r][3]=="UND"
print(abi,mode,"PASS",len(loads),"LOADs >=16KiB",hashlib.sha256(pathlib.Path(so).read_bytes()).hexdigest())
PY
    done
done
