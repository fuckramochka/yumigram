#!/usr/bin/env bash
# R6 exact StoryCaptions PCM-box-filter source extraction and R7 real JNI/Rust.
# No MediaCodec or ASR model simulation, no physical Android runtime claim.
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
base=${CAPTION_PCM_BASE_REV:-27cb87d76640cc5b938802f3e0510e910924c01a}
base=$(git -C "$root" rev-parse "$base^{commit}")
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
rustc=${RUSTC:-rustc}; cargo=${CARGO:-cargo}; javac=${JAVAC:-javac}; java=${JAVA:-java}
cc=${CC:-cc}; ld=${LD:-ld}; objcopy=${OBJCOPY:-objcopy}; ar=${AR:-ar}; nm=${NM:-nm}
header_root=${JNI_INCLUDE_ROOT:-${JAVA_HOME:-}/include}; header_platform=${JNI_INCLUDE_PLATFORM:-$header_root/linux}
[[ -f "$header_root/jni.h" && -f "$header_platform/jni_md.h" ]] || { echo "Set actual JNI headers" >&2; exit 1; }
jni=TMessagesProj/jni; owner=TMessagesProj/src/main/java/org/telegram/ui/Stories/recorder
pin=$(sed -n 's/^channel = "\(.*\)"$/\1/p' "$root/$jni/rust-bundle/rust-toolchain.toml")
[[ $("$rustc" --version | cut -d' ' -f2) == "$pin" ]]
echo "Exact R6 caption PCM oracle: $base; pinned Rust $pin"
candidate="$tmp/candidate"
paths=( "$jni/yumi-core/src/caption_pcm.rs" "$jni/yumi-core/bridge/caption_pcm_jni.c" "$jni/yumi-core/include/caption_pcm_bridge.h"
    "$owner/StoryCaptions.java" "$owner/CaptionPcmNative.java" "Tools/rust-migration/tests/CaptionPcmRustTest.java" )
for p in "${paths[@]}"; do mkdir -p "$candidate/$(dirname "$p")"; cp "$root/$p" "$candidate/$p"; done
git -C "$root" show "$base:$jni/yumi-core/include/yumi_core_bridge.h" > "$candidate/$jni/yumi-core/include/yumi_core_bridge.h"
git -C "$root" show "$base:$jni/exports.map" > "$candidate/$jni/exports.map"
(cd "$candidate"; sha256sum "${paths[@]}")
mapfile -t modules < <(git -C "$root" show "$base:$jni/rust-bundle/src/lib.rs" | sed -n 's/^mod \([a-zA-Z0-9_]*\);$/\1/p')
for mode in old-v1 present; do
    dst="$tmp/$mode"; mkdir -p "$dst/bundle/src"
    mapfile -t files < <(git -C "$root" ls-tree -r --name-only "$base" "$jni/yumi-core")
    for m in "${modules[@]}"; do files+=("$jni/rust-bundle/src/$m.rs"); done
    for p in "${files[@]}"; do mkdir -p "$dst/$(dirname "$p")"; git -C "$root" show "$base:$p" > "$dst/$p"; done
    if [[ $mode == present ]]; then cp "$candidate/$jni/yumi-core/src/caption_pcm.rs" "$dst/$jni/yumi-core/src/caption_pcm.rs"; echo 'pub mod caption_pcm;' >> "$dst/$jni/yumi-core/src/lib.rs"; fi
    cat > "$dst/bundle/Cargo.toml" <<TOML
[package]
name="caption-pcm-host"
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
    { echo 'extern crate yumi_core;'; for m in "${modules[@]}"; do echo "#[path=\"$dst/$jni/rust-bundle/src/$m.rs\"] mod $m;"; done; echo '#[unsafe(no_mangle)] pub extern "C" fn yumi_caption_pcm_test_anchor()->i32 {1}'; } > "$dst/bundle/src/lib.rs"
    CARGO_TARGET_DIR="$dst/target" "$cargo" generate-lockfile --offline --manifest-path "$dst/bundle/Cargo.toml"
    CARGO_TARGET_DIR="$dst/target" "$cargo" build --offline --locked --release --manifest-path "$dst/bundle/Cargo.toml"
    "$ld" -r --whole-archive "$dst/target/release/libcaption_pcm_host.a" -o "$dst/aggregate.o"
    "$objcopy" --wildcard --keep-global-symbol='yumi_core_*' --keep-global-symbol='yumi_caption_pcm_test_anchor' "$dst/aggregate.o"
    "$ar" rcD "$tmp/$mode.a" "$dst/aggregate.o"
    "$nm" -g --defined-only "$dst/aggregate.o" > "$dst/symbols.txt"
    grep -Eq ' T yumi_core_abi_version$' "$dst/symbols.txt"
    if [[ $mode == present ]]; then grep -Eq ' T yumi_core_caption_pcm_v1$' "$dst/symbols.txt"
    elif grep -q yumi_core_caption_pcm_v1 "$dst/symbols.txt"; then echo "Unexpected caption PCM symbol in base archive" >&2; exit 1; fi
done
cat > "$tmp/anchor.c" <<'C'
extern int yumi_caption_pcm_test_anchor(void);
int use_caption_pcm_test_anchor(void) { return yumi_caption_pcm_test_anchor(); }
C
cat > "$tmp/absent.c" <<'C'
int yumi_caption_pcm_test_anchor(void){return 1;}
C
cat > "$tmp/mismatch.c" <<'C'
#include <stdint.h>
#include <stddef.h>
#include <stdlib.h>
int yumi_caption_pcm_test_anchor(void){return 1;}
uint32_t yumi_core_abi_version(void){return 2;}
int32_t yumi_core_caption_pcm_v1(const int16_t* in,size_t n,uint8_t swap,uint32_t rate,uint32_t ch,double pos,float* out,size_t m,double* new_pos){
(void)in;(void)n;(void)swap;(void)rate;(void)ch;(void)pos;(void)out;(void)m;(void)new_pos;abort();}
C
cat > "$tmp/reject.c" <<'C'
#include <stdint.h>
#include <stddef.h>
#include <string.h>
int yumi_caption_pcm_test_anchor(void){return 1;}
uint32_t yumi_core_abi_version(void){return 1;}
/* Deliberately misbehaving scratch kernel: rejected status, overlong result
 * and nonfinite phase must never publish any Java output/pending bytes. */
int32_t yumi_core_caption_pcm_v1(const int16_t* in,size_t n,uint8_t swap,uint32_t rate,uint32_t ch,double pos,float* out,size_t m,double* new_pos){
    (void)in;(void)swap;(void)rate;(void)ch;(void)pos;
    if(m)out[0]=9999.0f;
    *new_pos=0;
    if(n%3==0)return -1;
    if(n%3==1)return (int32_t)m+1;
    uint64_t nan=UINT64_C(0x7ff8000000000000);memcpy(new_pos,&nan,sizeof(nan));return 1;
}
C
for name in anchor absent mismatch reject; do "$cc" -fPIC -O3 -Wall -Wextra -Werror -c "$tmp/$name.c" -o "$tmp/$name.o"; done
for mode in absent mismatch reject; do "$ar" rcD "$tmp/$mode.a" "$tmp/$mode.o"; done
"$cc" -std=c11 -fPIC -O3 -ffast-math -Wall -Wextra -Werror -I"$header_root" -I"$header_platform" \
    -c "$candidate/$jni/yumi-core/bridge/caption_pcm_jni.c" -o "$tmp/jni.o"
for mode in present old-v1 absent mismatch reject; do
    "$cc" -shared -Wl,--no-undefined -Wl,--version-script="$candidate/$jni/exports.map" \
        -o "$tmp/$mode.so" "$tmp/jni.o" "$tmp/anchor.o" "$tmp/$mode.a" -ldl -lpthread -lm
    "$nm" -D --defined-only "$tmp/$mode.so" > "$tmp/$mode-public.txt"
    grep -Eq ' T Java_org_telegram_ui_Stories_recorder_CaptionPcmNative_nativeAvailable$' "$tmp/$mode-public.txt"
    grep -Eq ' T Java_org_telegram_ui_Stories_recorder_CaptionPcmNative_nativeConvert$' "$tmp/$mode-public.txt"
    if grep -q yumi_core_ "$tmp/$mode-public.txt"; then echo "Internal ABI leaked" >&2; exit 1; fi
done
src="$tmp/java"; pkg="$src/org/telegram/ui/Stories/recorder"; mkdir -p "$pkg" "$src/org/telegram/messenger"
git -C "$root" show "$base:$owner/StoryCaptions.java" > "$tmp/old-StoryCaptions.java"
# Extract exact original loop/drain and actual R7 branch. Verify all owner
# bytes outside the import, per-decoder QA field and loop are identical.
python3 - "$tmp/old-StoryCaptions.java" "$candidate/$owner/StoryCaptions.java" "$pkg" <<'PY'
import pathlib,textwrap,sys
old,new=map(lambda p:pathlib.Path(p).read_text(),sys.argv[1:3]); dst=pathlib.Path(sys.argv[3]);
start=old.index('                        final double step = rate / 16000.0;')
end=old.index('                        pos -= frames;',start)+len('                        pos -= frames;'); legacy=old[start:end]
newstart=new.index('                        final int nativeWritten = nativePcm == null || pendingPos != 0 ? -1 :')
newend=new.index('\n                    }\n                    codec.releaseOutputBuffer(index, false);',newstart); branch=new[newstart:newend]
restored=(new[:newstart]+legacy+new[newend:]).replace('import org.telegram.messenger.BuildConfig;\n','').replace('        private final CaptionPcmNative nativePcm = BuildConfig.YUMI_CORE_QA_EXPERIMENT ? new CaptionPcmNative() : null;\n','')
assert restored==old,'unexpected StoryCaptions owner change'
# Assert the fallback is byte-for-byte the old loop with one nesting level.
assert ''.join('    '+line+'\n' for line in legacy.splitlines()) in branch+'\n','legacy loop changed'
drainstart=old.index('            if (pendingPos < pendingLen) {',old.index('private static final class AudioDecoder'))
drainend=old.index('\n            while (count < len && !outputDone)',drainstart); drain=old[drainstart:drainend]
indent=lambda s:textwrap.indent(textwrap.dedent(s),'        ')
header='package org.telegram.ui.Stories.recorder;\nimport java.nio.ShortBuffer;\nimport java.util.Arrays;\n'
(dst/'CaptionPcmOwnerOracle.java').write_text(header+'''class CaptionPcmOwnerOracle {
    double pos;
    float[] pending=new float[0];
    int pendingPos,pendingLen;
    int append(ShortBuffer samples,int rate,int ch,float[] out,int off,int len,int count) {
        final int frames=samples.remaining()/ch;
'''+indent(legacy)+'''
        return count;
    }
    int drain(float[] out,int off,int len){int count=0;
'''+indent(drain)+'''
        return count;
    }
}
''')
# Test-only observation added before the real branch; no transform changes.
branch=branch.replace('if (nativeWritten >= 0)', 'nativeUsed = nativeWritten >= 0;\n                        if (nativeWritten >= 0)',1)
(dst/'CaptionPcmOwnerCandidate.java').write_text(header+'''class CaptionPcmOwnerCandidate extends CaptionPcmOwnerOracle {
    private final CaptionPcmNative nativePcm;
    boolean nativeUsed;
    CaptionPcmOwnerCandidate(){this(org.telegram.messenger.BuildConfig.YUMI_CORE_QA_EXPERIMENT);}
    CaptionPcmOwnerCandidate(boolean enabled){nativePcm=enabled?new CaptionPcmNative():null;}
    @Override int append(ShortBuffer samples,int rate,int ch,float[] out,int off,int len,int count) {
        final int frames=samples.remaining()/ch;
'''+indent(branch)+'''
        return count;
    }
}
''')
PY
cp "$candidate/$owner/CaptionPcmNative.java" "$candidate/Tools/rust-migration/tests/CaptionPcmRustTest.java" "$pkg/"
for flag in false true; do
    echo "package org.telegram.messenger; public final class BuildConfig { public static final boolean YUMI_CORE_QA_EXPERIMENT=$flag; }" > "$src/org/telegram/messenger/BuildConfig.java"
    mkdir -p "$tmp/classes-$flag"; mapfile -t java_files < <(find "$src" -name '*.java' | sort)
    "$javac" --release 17 -d "$tmp/classes-$flag" "${java_files[@]}"
done
"$rustc" --edition=2024 --test "$candidate/$jni/yumi-core/src/caption_pcm.rs" -o "$tmp/caption-unit"; "$tmp/caption-unit"
"$java" -Xcheck:jni -Xmx768m -cp "$tmp/classes-true" org.telegram.ui.Stories.recorder.CaptionPcmRustTest "$tmp/present.so" present full
for mode in old-v1 absent mismatch reject; do
    "$java" -Xcheck:jni -Xmx768m -cp "$tmp/classes-true" org.telegram.ui.Stories.recorder.CaptionPcmRustTest "$tmp/$mode.so" "$mode" quick
done
"$java" -Xcheck:jni -Xmx768m -cp "$tmp/classes-true" org.telegram.ui.Stories.recorder.CaptionPcmRustTest - no-jni quick
"$java" -Xcheck:jni -Xmx768m -cp "$tmp/classes-false" org.telegram.ui.Stories.recorder.CaptionPcmRustTest "$tmp/present.so" present quick
if [[ ${CAPTION_PCM_BENCHMARK:-true} == true ]]; then
    "$java" -Xms768m -Xmx768m -cp "$tmp/classes-true" org.telegram.ui.Stories.recorder.CaptionPcmRustTest "$tmp/present.so" present bench
fi

# Optional independent Android ELF qualification with the official pinned NDK.
# Uses actual production-style fat-LTO aggregate and C JNI, not full tgrust/APK.
if [[ -n ${CAPTION_PCM_NDK_ROOT:-} ]]; then
    ndk=$(realpath "$CAPTION_PCM_NDK_ROOT")
    grep -Eq '^Pkg.Revision = 27.2.12479018$' "$ndk/source.properties"
    bin="$ndk/toolchains/llvm/prebuilt/linux-x86_64/bin"
    # A scoped ELF uses synthetic JNI lifecycle entry points as the existing
    # strong archive reference; the real app provides its own JNI_OnLoad.
    cat > "$tmp/android-anchor.c" <<'C'
#include <jni.h>
extern int yumi_caption_pcm_test_anchor(void);
JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM* vm, void* reserved) {
    (void)vm; (void)reserved; return yumi_caption_pcm_test_anchor() == 1 ? JNI_VERSION_1_6 : JNI_ERR;
}
JNIEXPORT void JNICALL JNI_OnUnload(JavaVM* vm, void* reserved) { (void)vm; (void)reserved; }
C
    for pair in 'aarch64-linux-android:aarch64-linux-android' 'armv7-linux-androideabi:armv7a-linux-androideabi' 'i686-linux-android:i686-linux-android' 'x86_64-linux-android:x86_64-linux-android'; do
        target=${pair%:*}; triple=${pair#*:}; clang="$bin/$triple"21-clang; dir="$tmp/ndk-$target"; mkdir -p "$dir"
        CARGO_TARGET_DIR="$tmp/ndk-target" "$cargo" build --offline --locked --release --target "$target" --manifest-path "$tmp/present/bundle/Cargo.toml"
        "$bin/ld.lld" -r --whole-archive "$tmp/ndk-target/$target/release/libcaption_pcm_host.a" --no-whole-archive -o "$dir/aggregate.o"
        "$bin/llvm-objcopy" --wildcard --keep-global-symbol='yumi_core_*' --keep-global-symbol='yumi_caption_pcm_test_anchor' "$dir/aggregate.o"
        "$bin/llvm-nm" --extern-only --defined-only "$dir/aggregate.o" > "$dir/prelinked-symbols.txt"
        grep -Eq ' T yumi_core_caption_pcm_v1$' "$dir/prelinked-symbols.txt"
        "$bin/llvm-ar" rcD "$dir/present.a" "$dir/aggregate.o"
        "$clang" -fPIC -O3 -Wall -Wextra -Werror -c "$tmp/android-anchor.c" -o "$dir/anchor.o"
        for name in absent mismatch reject; do "$clang" -fPIC -O3 -Wall -Wextra -Werror -c "$tmp/$name.c" -o "$dir/$name.o"; done
        for mode in absent mismatch reject; do "$bin/llvm-ar" rcD "$dir/$mode.a" "$dir/$mode.o"; done
        "$clang" -std=c11 -fPIC -O3 -Wall -Wextra -Werror -flto=full -ffast-math -fvisibility=hidden -ffunction-sections -fdata-sections \
            -c "$candidate/$jni/yumi-core/bridge/caption_pcm_jni.c" -o "$dir/jni.o"
        for mode in present absent mismatch reject; do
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
assert 'Java_org_telegram_ui_Stories_recorder_CaptionPcmNative_nativeAvailable' in dyn
assert 'Java_org_telegram_ui_Stories_recorder_CaptionPcmNative_nativeConvert' in dyn
if mode=='absent':
    for name in ('yumi_core_abi_version','yumi_core_caption_pcm_v1'):
        assert any(name in line and 'WEAK' in line and 'UND' in line for line in dyn.splitlines()),name
else:
    assert 'yumi_core_caption_pcm_v1' not in dyn,"unexpected public caption PCM ABI"
print(f"PASS Android API21 caption PCM scoped shared ELF {target} {mode}; {len(loads)} LOAD align >=16KiB")
PYTHON
        done
    done
fi
