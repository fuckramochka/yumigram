#!/usr/bin/env python3
"""Compile exact candidate owner entry, Java bridge, C JNI and Rust ABI with
legacy source oracle and present/absent/mismatch native modes. Host-only.
"""
from pathlib import Path
import os, shutil, subprocess, tempfile
from check_exact_oracle import HERE, REPO, JAVA_ORACLE, PARSE, RANGES, DATA_DECL, make_cases, encode_units, units

def run(cmd,**kw):
    subprocess.run(cmd,check=True,**kw)

def main():
    src=REPO/"TMessagesProj/src/main/java/org/telegram/messenger"
    native=REPO/"TMessagesProj/jni"
    actual=(src/"Emoji.java").read_text()
    actual_ranges=actual[actual.index("    public static class EmojiSpanRange"):actual.index("    public static boolean fullyConsistsOfEmojis")]
    actual_parse=actual[actual.index("    public static ArrayList<EmojiSpanRange> parseEmojis(CharSequence cs, int[] emojiOnly)"):actual.index("    public static CharSequence replaceEmoji(")]
    assert actual_ranges==RANGES
    # The candidate adds one guard and keeps the entire exact legacy method body.
    expected_start=PARSE.index("        ArrayList<EmojiSpanRange> emojis")
    actual_start=actual_parse.index("        ArrayList<EmojiSpanRange> emojis")
    assert PARSE[expected_start:]==actual_parse[actual_start:]
    toolbin=REPO.parent/"Yumigram-Rust-Toolchain/bin"
    env=os.environ.copy(); env["PATH"]=str(toolbin)+os.pathsep+env["PATH"]
    headers=Path(os.environ.get("JNI_HEADERS",str(REPO.parent/"Yumigram-Rust-Toolchain/jni-headers")))
    android=Path(os.environ.get("ANDROID_JAR",str(REPO.parent/"Yumior-qa-sdk/android-36/android.jar")))
    java_wrapper=REPO.parent/"Yumior-qa-sdk/bin/javac"
    javac=shutil.which("javac") or str(java_wrapper)
    with tempfile.TemporaryDirectory(prefix="r3-emoji-prod-") as raw:
        d=Path(raw)
        java=d/"java";java.mkdir()
        package="package org.telegram.messenger;\nimport java.util.*;\n"
        (java/"Emoji.java").write_text(package+"public class Emoji {\n"+actual_ranges+actual_parse+"\n}\n")
        (java/"LegacyEmoji.java").write_text(package+"import org.telegram.messenger.Emoji.EmojiSpanRange;\nclass LegacyEmoji {\n"+PARSE+"\n}\n")
        (java/"FileLog.java").write_text(package+"class FileLog { static void e(Exception e){ throw new AssertionError(e); } }")
        (java/"EmojiData.java").write_text(package+"class EmojiData {\n"+DATA_DECL+"\nstatic final HashMap<Character,Boolean> dataCharsMap=new HashMap<>();\nstatic{for(char c:dataChars)dataCharsMap.put(c,true);}\n}\n")
        shutil.copy(src/"EmojiRustBridge.java",java)
        shutil.copy(HERE/"ProductionBridgeTest.java",java)
        for enabled in ("true","false"):
            (java/"BuildConfig.java").write_text(package+"class BuildConfig { static final boolean YUMI_CORE_QA_EXPERIMENT="+enabled+"; }")
            out=d/("classes-"+enabled);out.mkdir()
            run([javac,"-source","17","-target","17","-cp",str(android),"-d",str(out),*map(str,java.glob("*.java"))])
        print("API36 scoped Java owner + exact bridge sources compiled (source/target 17)",flush=True)

        # Real production C JNI in each mode. Native ABI module is compiled from
        # exact source with the corresponding Rust core module; full bundle link
        # and Android packaging are separately gated.
        c=native/"yumi-core/bridge/yumi_emoji_jni.c"
        args=["cc","-O2","-Wall","-Wextra","-Werror","-shared","-fPIC","-I",str(headers),"-I",str(headers/"linux"),str(c)]
        for mode in ("present","absent","mismatch","no-capability"):
            so=d/f"{mode}.so"
            if mode=="absent":
                run([*args,"-o",str(so)])
                continue
            rs=d/f"{mode}.rs";lib=d/f"{mode}.a"
            abi=2 if mode=="mismatch" else 1
            sources=f'# [path="{native/"yumi-core/src/emoji.rs"}"] pub mod emoji;\nextern crate self as yumi_core;\n'
            if mode!="no-capability":sources+=f'# [path="{native/"rust-bundle/src/emoji_bridge.rs"}"] mod emoji_bridge;\n'
            sources+=f'#[unsafe(no_mangle)]pub extern "C" fn yumi_core_abi_version()->u32{{{abi}}}\n'
            rs.write_text(sources)
            run(["rustc","--edition=2024","-O","-C","panic=abort","--crate-type","staticlib",str(rs),"-o",str(lib)],env=env)
            run([*args,"-Wl,--whole-archive",str(lib),"-Wl,--no-whole-archive","-ldl","-lpthread","-lm","-o",str(so)])
        _,cases=make_cases()
        # Long-input selection cases are in addition to the parser corpus.
        cases += [(init,units(s)) for init in ("-",0,7,2**31-1)
                  for s in ("words "*512+"☕", "😀"*1024, "text "*1000+"👩‍🚒", "a"*16383+"☕", "a"*16384+"☕", "a"*1023+"☕")]
        payload="".join(f"{n} {encode_units(a)}\n" for n,a in cases).encode()
        for mode in ("present","absent","mismatch","no-capability"):
            command=["java","-Xms128m","-Xmx256m","-XX:+UseSerialGC","-cp",str(d/"classes-true"),"org.telegram.messenger.ProductionBridgeTest",str(d/(mode+".so")),mode]
            if mode=="present" and os.environ.get("R3_EMOJI_BENCHMARK")=="1":command.append("benchmark")
            run(command,input=payload)
        run(["java","-cp",str(d/"classes-false"),"org.telegram.messenger.ProductionBridgeTest",str(d/"present.so"),"present"],input=payload)
if __name__=="__main__":main()
