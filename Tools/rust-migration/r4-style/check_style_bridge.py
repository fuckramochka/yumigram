#!/usr/bin/env python3
"""Exact safe style owner source, real Rust/JNI and Java algorithm control.
No actual user text, link URLs, account data, or Android rendering."""
from pathlib import Path
import hashlib, os, re, shutil, subprocess, tempfile
HERE=Path(__file__).resolve().parent
REPO=HERE.parents[2]
PIN="f04ace45b68add2621f5ff475fdb7a090ba56f4c"

def git(path):return subprocess.check_output(["git","-C",str(REPO),"show",f"{PIN}:{path}"],text=True)
def run(cmd,**kwargs):subprocess.run(cmd,check=True,**kwargs)

def main():
    app=REPO/"TMessagesProj/src/main/java/org/telegram/messenger"
    native=REPO/"TMessagesProj/jni"
    prefix="TMessagesProj/src/main/java/org/telegram/"
    file_path=prefix+"messenger/MediaDataController.java"
    baseline=git(file_path);actual=(app/"MediaDataController.java").read_text()
    style=git(prefix+"ui/Components/TextStyleSpan.java")
    start="    public static ArrayList<TextStyleSpan.TextStyleRun> getTextStyleRuns("
    end="    public void addStyle(int flags"
    base_methods=baseline[baseline.index(start):baseline.index(end,baseline.index(start))]
    actual_methods=actual[actual.index(start):actual.index(end,actual.index(start))]
    guard_start=actual_methods.index("        // Preserve Java's validated entity classification")
    guard_end=actual_methods.index("        Arrays.sort(boundaries",guard_start)
    assert actual_methods[:guard_start]+actual_methods[guard_end:]==base_methods
    constants=baseline[baseline.index("    public static final int MAX_STYLE_RUNS_COUNT"):baseline.index("    public static final int MAX_LINKS_COUNT")]
    # prepare() copies the exact Java classification section; only adds return
    # at the boundary instead of segment composition. No handwritten classifier.
    safe_start=base_methods.index("    private static ArrayList<TextStyleSpan.TextStyleRun> getTextStyleRunsSafe(")
    prep_end=base_methods.index("        if (boundariesCount == 0)",safe_start)
    prepare=base_methods[safe_start:prep_end].replace("private static","static",1).replace("getTextStyleRunsSafe(","prepare(",1)
    prepare+="        return entityRuns;\n    }\n"
    api36=REPO.parent/"Yumior-qa-sdk/android-36/android.jar"
    javac=shutil.which("javac") or str(REPO.parent/"Yumior-qa-sdk/bin/javac")
    env=os.environ.copy();env["PATH"]=str(REPO.parent/"Yumigram-Rust-Toolchain/bin")+os.pathsep+env["PATH"]
    headers=Path(os.environ.get("JNI_HEADERS",str(REPO.parent/"Yumigram-Rust-Toolchain/jni-headers")))
    with tempfile.TemporaryDirectory(prefix="r4-style-") as raw:
        tmp=Path(raw);src=tmp/"java";src.mkdir()
        package="package org.telegram.messenger;\nimport java.util.*;\nimport org.telegram.tgnet.TLRPC;\nimport org.telegram.ui.Components.TextStyleSpan;\n"
        base=base_methods.replace("private static ArrayList<TextStyleSpan.TextStyleRun> getTextStyleRunsSafe(","static ArrayList<TextStyleSpan.TextStyleRun> getTextStyleRunsSafe(",1)
        (src/"LegacyMediaDataController.java").write_text(package+"class LegacyMediaDataController {\n"+constants+base+prepare+"\n}\n")
        (src/"MediaDataController.java").write_text(package+"class MediaDataController {\n"+constants+actual_methods+"\n}\n")
        control=actual_methods.replace("TextStyleRustBridge.tryProject(entityRuns, text.length())","TextStyleRustBridge.tryProject(entityRuns, text.length(), JavaSweepControl::project)")
        (src/"ControlMediaDataController.java").write_text(package+"class ControlMediaDataController {\n"+constants+control+"\n}\n")
        (src/"TextStyleSpan.java").write_text("package org.telegram.ui.Components;\nimport org.telegram.tgnet.TLRPC;\npublic class TextStyleSpan {\n"+
            style[style.index("    public static class TextStyleRun {"):style.index("        public void applyStyle(")]+"\n}\n"+
            "\n".join(re.findall(r"(?m)^    public final static int FLAG_STYLE_[^;]+;",style))+"\n}\n")
        names=sorted(set(re.findall(r"TLRPC\.(TL_[a-zA-Z0-9_]+)",base_methods)))
        (src/"TLRPC.java").write_text("package org.telegram.tgnet;\npublic class TLRPC {public static class MessageEntity{public int offset,length;}\n"+
            "\n".join("public static class "+name+" extends MessageEntity{}" for name in names)+"\n}\n")
        shutil.copy(app/"TextStyleRustBridge.java",src);shutil.copy(HERE/"StyleBridgeTest.java",src);shutil.copy(HERE/"JavaSweepControl.java",src)
        for enabled in ("true","false"):
            out=tmp/("classes-"+enabled);out.mkdir()
            (src/"BuildConfig.java").write_text(package+"class BuildConfig{static final boolean YUMI_CORE_QA_EXPERIMENT="+enabled+";}")
            run([javac,"-source","17","-target","17","-cp",str(api36),"-d",str(out),*map(str,src.glob("*.java"))])
        print("API36 scoped actual Java source/target17 compile PASS",flush=True)
        c=native/"yumi-core/bridge/yumi_style_runs_jni.c"
        common=["cc","-O2","-Wall","-Wextra","-Werror","-shared","-fPIC","-I",str(headers),"-I",str(headers/"linux"),str(c)]
        for mode in ("present","absent","mismatch","no-capability"):
            so=tmp/(mode+".so")
            if mode=="absent":run([*common,"-o",str(so)]);continue
            rs=tmp/(mode+".rs");archive=tmp/(mode+".a")
            abi=2 if mode=="mismatch" else 1
            sources=f'#[path="{native/"yumi-core/src/style_runs.rs"}"] pub mod style_runs;\nextern crate self as yumi_core;\n'
            if mode!="no-capability":sources+=f'#[path="{native/"rust-bundle/src/style_runs_bridge.rs"}"] mod style_runs_bridge;\n'
            sources+=f'#[unsafe(no_mangle)]pub extern "C" fn yumi_core_abi_version()->u32{{{abi}}}\n'
            rs.write_text(sources)
            run(["rustc","--edition=2024","-O","-C","panic=abort","--crate-type","staticlib",str(rs),"-o",str(archive)],env=env)
            run([*common,"-Wl,--whole-archive",str(archive),"-Wl,--no-whole-archive","-ldl","-lm","-lpthread","-o",str(so)])
        count=os.environ.get("R4_STYLE_CASES","600")
        for mode in ("present","absent","mismatch","no-capability"):
            args=["java","-Xms128m","-Xmx256m","-XX:+UseSerialGC","-cp",str(tmp/"classes-true"),"org.telegram.messenger.StyleBridgeTest",str(tmp/(mode+".so")),mode,count]
            if mode=="present" and os.environ.get("R4_STYLE_BENCHMARK")=="1":args.append("benchmark")
            run(args)
        run(["java","-Xms128m","-Xmx256m","-XX:+UseSerialGC","-cp",str(tmp/"classes-false"),"org.telegram.messenger.StyleBridgeTest",str(tmp/"present.so"),"present",count])
        print("Exact original Java dispatcher/safe/legacy methods SHA256",hashlib.sha256(base_methods.encode()).hexdigest())
if __name__=="__main__":main()
