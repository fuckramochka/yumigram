#!/usr/bin/env python3
"""Compile all manifest-listed real JNI C sources against javac-generated exact
native declaration headers. Name-only checks cannot detect descriptor drift.
Pinned git tree, temporary files only; no dependencies or app source touched.
"""
import collections,hashlib,os,re,shutil,subprocess,tempfile
from pathlib import Path
HERE=Path(__file__).resolve().parent; REPO=HERE.parents[2]
PIN=os.environ.get("YUMI_WIRING_TREE","8990bf2")
def get(p):return subprocess.check_output(["git","-C",str(REPO),"show",f"{PIN}:{p}"]).decode()
def run(c,**kw):return subprocess.run(c,check=True,**kw)
PREFIX="TMessagesProj/jni/"
JAVA="TMessagesProj/src/main/java/"
manifest=[line.split() for line in get(PREFIX+"yumi-core/include/yumi_core_jni_exports.txt").splitlines() if line.strip() and not line.startswith("#")]
classes=collections.defaultdict(list);sources=collections.defaultdict(set)
for path,sym in manifest:
    dotted,method=sym.removeprefix("Java_").rsplit("_",1); classname=dotted.replace("_",".")
    src=get(JAVA+classname.replace(".","/")+".java")
    matches=re.findall(r"\b(?:private\s+|public\s+|protected\s+)?static\s+native\s+[\w.\[\]]+\s+"+re.escape(method)+r"\s*\([^;{}]*?\)\s*;",src,re.S)
    assert len(matches)==1,(classname,method,matches)
    classes[classname].append(matches[0]);sources[path].add(dotted+".h")
rules=get("TMessagesProj/proguard-rules.pro");cmake=get(PREFIX+"CMakeLists.txt")
assert all(x in rules for x in ("-dontobfuscate","-dontshrink","-dontoptimize"))
for name in classes:
    assert name in rules or name.rsplit(".",1)[0]+".*" in rules
for path in sources:assert cmake.count(path)==1,path
gradle=get("TMessagesProj/build.gradle")
assert 'project.findProperty("yumiCoreExperiment") == "true"' in gradle
assert 'YUMI_CORE_QA_EXPERIMENT", yumiCoreQaExperiment.toString()' in gradle
assert '-DYUMI_CORE_WAVEFORM_EXPERIMENT=${yumiCoreQaExperiment ? \'ON\' : \'OFF\'}' in gradle
assert 'minSdkVersion 24' in gradle
assert 'option(YUMI_CORE_WAVEFORM_EXPERIMENT "Use Rust waveform kernels where available" OFF)' in cmake
with tempfile.TemporaryDirectory(prefix="yumi-jni-prototypes-") as raw:
    d=Path(raw);(d/"headers").mkdir();(d/"classes").mkdir()
    for name,methods in classes.items():
        path=d/"java"/(name.replace(".","/")+".java");path.parent.mkdir(parents=True,exist_ok=True)
        pkg,clazz=name.rsplit(".",1)
        path.write_text("package "+pkg+";\nimport java.nio.*;\npublic class "+clazz+"{\n"+"\n".join(methods)+"\n}\n")
    javac=shutil.which("javac") or str(REPO.parent/"Yumior-qa-sdk/bin/javac")
    run([javac,"-source","17","-target","17","-h",str(d/"headers"),"-d",str(d/"classes"),*map(str,(d/"java").rglob("*.java"))])
    files=subprocess.check_output(["git","-C",str(REPO),"ls-tree","-r","--name-only",PIN,"--",PREFIX+"yumi-core/include"]).decode().splitlines()
    for p in files+[PREFIX+p for p in sources]:
        dst=d/p;dst.parent.mkdir(parents=True,exist_ok=True);dst.write_text(get(p))
    ndk=REPO.parent/"Yumigram-Rust-NDK/android-ndk-r27c/toolchains/llvm/prebuilt/linux-x86_64/bin"
    hostheaders=REPO.parent/"Yumigram-Rust-Toolchain/jni-headers"
    count=0
    for abi in ("host","aarch64-linux-android24","armv7a-linux-androideabi24","i686-linux-android24","x86_64-linux-android24"):
        compiler=["cc","-I",str(hostheaders),"-I",str(hostheaders/"linux")] if abi=="host" else [str(ndk/(abi+"-clang"))]
        for path,headers in sources.items():
            cmd=compiler+["-std=c11","-Wall","-Wextra","-Werror","-fsyntax-only"]
            for h in sorted(headers):cmd+=["-include",str(d/"headers"/h)]
            run(cmd+[str(d/PREFIX/path)]);count+=1
        print("PASS",abi,len(sources),"JNI C sources",flush=True)
    # A linked old archive / wrong ABI must return fallback without invoking
    # a missing capability or touching caller-owned arrays and direct buffers.
    run([javac,"-source","17","-target","17","-cp",str(d/"classes"),"-d",str(d/"classes"),str(HERE/"AllBridgeFallbackTest.java")])
    abi_symbols=[line.split()[1] for line in get(PREFIX+"yumi-core/include/yumi_core_exports.txt").splitlines()
                 if line.strip() and not line.startswith("#")]
    for mode in ("absent","old-v1","bad-abi"):
        stub=d/(mode+".c")
        code="#include <stdint.h>\n#include <stdlib.h>\n"
        if mode!="absent":code+="uint32_t yumi_core_abi_version(void){return "+("1" if mode=="old-v1" else "2")+";}\n"
        if mode=="bad-abi":
            code+="\n".join("void "+sym+"(void){abort();}" for sym in abi_symbols if sym!="yumi_core_abi_version")
        stub.write_text(code)
        so=d/(mode+".so")
        run(["cc","-shared","-fPIC","-O2","-Wl,--no-undefined","-I",str(hostheaders),"-I",str(hostheaders/"linux"),
             *[str(d/PREFIX/path) for path in sources],str(stub),"-o",str(so)])
        args=["java","-Xcheck:jni","-cp",str(d/"classes"),"AllBridgeFallbackTest",str(so)]
        if any("CaptionPcmNative" in c for c in classes):args.append("caption")
        run(args)
    # Negative control: mutate one JNI prototype in temp C source while leaving
    # its Java declaration/header intact; must reject a type mismatch.
    path=next(p for p,hs in sources.items() if any("DialogSortRustBridge" in h for h in hs))
    src=d/PREFIX/path;old=src.read_text();new=re.sub(r"\bjboolean\s+(filter\w*)",r"jint \1",old,count=1)
    assert old!=new
    src.write_text(new)
    result=subprocess.run(["cc","-I",str(hostheaders),"-I",str(hostheaders/"linux"),"-std=c11","-Werror","-fsyntax-only","-include",str(d/"headers"/next(iter(sources[path]))),str(src)],capture_output=True,text=True)
    assert result.returncode!=0 and "conflicting types" in result.stderr,result.stderr
    print("PASS negative JNI argument-type mismatch rejected")
    print(f"PASS {len(manifest)} exact Java signatures, {len(classes)} classes, {count} compile checks and keep/QA gates; tree {PIN}")
