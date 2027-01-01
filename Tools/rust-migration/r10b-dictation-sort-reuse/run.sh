#!/usr/bin/env bash
set -Eeuo pipefail
here="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)"
root="$(cd -- "$here/../../.." && pwd)"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
headers="${JNI_INCLUDE_ROOT:?Set JNI_INCLUDE_ROOT}"
rustc="${RUSTC:-rustc}"
jni="$root/TMessagesProj/jni"
base="${1:-f04ace45b68add2621f5ff475fdb7a090ba56f4c}"
dir=TMessagesProj/src/main/java/org/telegram/ui/Dictation
git -C "$root" show "$base:$dir/DictationRebuild.java" > "$work/baseline.java"
python3 - "$work/baseline.java" "$root/$dir/DictationRebuild.java" "$work/DictationSortAudit.java" <<'PY'
from pathlib import Path
import sys
old=Path(sys.argv[1]).read_text();new=Path(sys.argv[2]).read_text()
def method(text,sig):
    a=text.index(sig);b=text.index("{",a)+1;depth=1
    while depth:
        depth+=(text[b]=="{")-(text[b]=="}");b+=1
    return text[a:b]
assert method(old,"private int sample(")==method(new,"private int sample(")
a=method(old,"private static void sortByD(").replace("sortByD(","oldSort(")
b=method(new,"private static void sortByD(")
Path(sys.argv[3]).write_text(r'''
package org.telegram.ui.Dictation;
import java.util.Random;
import org.telegram.ui.VoiceLive.VoiceDustTripletSort;
final class BuildConfig { static boolean YUMI_CORE_QA_EXPERIMENT; }
public final class DictationSortAudit {
    OLD
    CURRENT
    public static void main(String[]args){
        if(args.length>0)System.load(args[0]);
        Random r=new Random(599);
        long checks=0;
        for(boolean qa:new boolean[]{false,true}){
            BuildConfig.YUMI_CORE_QA_EXPERIMENT=qa;
            for(int n:new int[]{0,1,40,511,512,1000,1340,4096,4097}){
                for(int i=0;i<30;i++){
                    float[] old=new float[n*3+7];
                    for(int k=0;k<old.length;k++) old[k]=k%7==0?0f:k%3==2&&k%2==0?-0f:Float.intBitsToFloat(r.nextInt());
                    float[] actual=old.clone();
                    oldSort(old,n);sortByD(actual,n);
                    for(int j=0;j<old.length;j++){
                        if(Float.floatToRawIntBits(old[j])!=Float.floatToRawIntBits(actual[j]))throw new AssertionError("data or tail mismatch");
                        checks++;
                    }
                }
            }
        }
        System.out.println("PASS "+checks+" exact extracted DictationRebuild sort and untouched tail floats");
    }
}
'''.replace("OLD",a).replace("CURRENT",b))
PY
cat > "$work/lib.rs" <<RUST
extern crate self as yumi_core;
#[path="$jni/yumi-core/src/voice_triplet_sort.rs"]
pub mod voice_triplet_sort;
#[path="$jni/rust-bundle/src/yumi_voice_sort_bridge.rs"]
mod yumi_voice_sort_bridge;
#[unsafe(no_mangle)] pub extern "C" fn yumi_core_abi_version()->u32{1}
RUST
"$rustc" --edition=2024 --crate-type=staticlib -C opt-level=3 -C codegen-units=1 -C lto=fat -C panic=abort "$work/lib.rs" -o "$work/libsort.a"
cc -shared -O3 -fPIC -Wall -Wextra -Werror -I"$headers" -I"$headers/linux" "$jni/yumi-core/bridge/voice_triplet_sort_jni.c" \
    -Wl,--whole-archive "$work/libsort.a" -Wl,--no-whole-archive -Wl,--version-script="$jni/exports.map" \
    -ldl -lpthread -lm -Wl,--no-undefined -o "$work/libsort-present.so"
java -m jdk.compiler/com.sun.tools.javac.Main -source 17 -target 17 -Xlint:-options -d "$work/classes" \
    "$work/DictationSortAudit.java" "$root/TMessagesProj/src/main/java/org/telegram/ui/VoiceLive/VoiceDustTripletSort.java"
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.Dictation.DictationSortAudit
java -Xcheck:jni -cp "$work/classes" org.telegram.ui.Dictation.DictationSortAudit "$work/libsort-present.so"
