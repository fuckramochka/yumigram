#!/usr/bin/env python3
"""Compile/link exact applySoftLight owner with real NDK JNI/AndroidBitmap headers.

Four ABIs x missing/ABI1/ABI2, isolated shared objects; not the complete APK,
not device execution. Uses the requested NDK and selected Rust target std.
"""
import argparse
import os
from pathlib import Path
import subprocess
import tempfile

ROOT=Path(__file__).resolve().parents[2]
JNI=ROOT/"TMessagesProj/jni"
SOURCE=(JNI/"image.cpp").read_text()
SYMBOL="Java_org_telegram_messenger_Utilities_applySoftLight"
start=SOURCE.index("static uint8_t g_sl_lut")
end=SOURCE.index("// ---------------------------------------------------------------------------",SOURCE.index("    return JNI_TRUE;",SOURCE.index(SYMBOL,start)))
BODY=SOURCE[start:end]
CORE="yumi_core_softlight_partial_v1"
VERSION="yumi_core_abi_version"
TARGETS={
    "arm64-v8a":("aarch64-linux-android","aarch64-linux-android"),
    "armeabi-v7a":("armv7-linux-androideabi","armv7a-linux-androideabi"),
    "x86":("i686-linux-android","i686-linux-android"),
    "x86_64":("x86_64-linux-android","x86_64-linux-android"),
}

def run(args):
    subprocess.run([str(a) for a in args],check=True)

def capture(args):
    return subprocess.check_output([str(a) for a in args],text=True)

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--ndk",required=True,type=Path)
    args=p.parse_args()
    bins=args.ndk.resolve()/"toolchains/llvm/prebuilt/linux-x86_64/bin"
    rustc=os.environ.get("RUSTC","rustc")
    checked=0
    with tempfile.TemporaryDirectory(prefix="softlight-ndk-") as d:
        tmp=Path(d)
        (tmp/"owner.cpp").write_text(
            '#include <jni.h>\n#include <android/bitmap.h>\n#include <stdint.h>\n#include <limits.h>\n'
            '#include <mutex>\n#include <cmath>\n#include <cstring>\n'
            '#include "yumi-core/include/yumi_image_softlight.h"\nextern "C" {\n'+BODY+"}\n")
        (tmp/"version.cpp").write_text('#include <stdint.h>\nextern "C" uint32_t yumi_core_abi_version() {return TEST_VERSION;}\n')
        for abi,(rs,clang) in TARGETS.items():
            cxx=bins/(clang+"21-clang++")
            flags=["-O2","-fPIC","-std=c++17","-ffast-math","-funroll-loops",
                   "-fno-strict-aliasing","-fno-math-errno",
                   "-DYUMI_CORE_IMAGE_SOFTLIGHT_EXPERIMENT=1","-I",JNI]
            owner=tmp/"owner.o"
            archive=tmp/"image.a"
            run([cxx,*flags,"-c",tmp/"owner.cpp","-o",owner])
            run([rustc,"--edition=2024","--crate-type=staticlib","--target",rs,
                 "-C","opt-level=3","-C","panic=abort","-C","codegen-units=1",
                 "--crate-name","softlight_android",JNI/"yumi-core/src/image_softlight.rs",
                 "-o",archive])
            for mode in ("missing","present","mismatch"):
                lib=tmp/(f"{abi}-{mode}.so")
                extra=[]
                if mode!="missing":
                    run([cxx,*flags,"-DTEST_VERSION="+("1" if mode=="present" else "2"),
                         "-c",tmp/"version.cpp","-o",tmp/"version.o"])
                    extra=[tmp/"version.o","-Wl,-u,"+CORE,archive]
                run([cxx,"-shared","-Wl,--no-undefined","-Wl,-z,max-page-size=16384",
                     owner,*extra,"-ljnigraphics","-ldl","-llog","-lm","-o",lib])
                syms=capture([bins/"llvm-nm","-D",lib])
                lines={ln.split()[-1]:ln.split()[-2] for ln in syms.splitlines() if len(ln.split())>=2}
                assert lines.get(SYMBOL)=="T",(abi,mode,lines.get(SYMBOL))
                if mode=="missing":
                    assert lines.get(CORE)=="w" and lines.get(VERSION)=="w",(abi,mode,lines)
                else:
                    assert lines.get(CORE)=="T" and lines.get(VERSION)=="T",(abi,mode,lines)
                loads=[ln.split() for ln in capture([bins/"llvm-readelf","-lW",lib]).splitlines()
                       if ln.strip().startswith("LOAD ")]
                assert loads and all(int(row[-1],16)>=16384 for row in loads),(abi,mode,loads)
                checked+=1
                print(f"PASS {abi} {mode}: JNI/optional symbols, {len(loads)} aligned LOAD entries")
            archive.unlink()
        print(f"PASS {checked} isolated real NDK links")

if __name__=="__main__":
    main()
