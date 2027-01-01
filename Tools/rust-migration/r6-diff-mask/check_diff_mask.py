#!/usr/bin/env python3
"""Exact MarkdownParser mask source, immutable sequence fixture,
isolated native JNI timing. No actual diff/text or user data."""
from pathlib import Path
import os,shutil,subprocess,tempfile,hashlib
HERE=Path(__file__).resolve().parent
REPO=HERE.parents[2]
PATH="TMessagesProj/src/main/java/org/telegram/ui/Components/MarkdownParser.java"
PIN="f04ace45b68add2621f5ff475fdb7a090ba56f4c"
def run(cmd,**kw):subprocess.run(cmd,check=True,**kw)
def main():
    base=subprocess.check_output(["git","-C",str(REPO),"show",f"{PIN}:{PATH}"],text=True)
    actual=(REPO/PATH).read_text()
    start="    public static final int DIFF_LINE_CONTEXT"
    end="    public static TLGen_WebPage fromMarkdown"
    original=base[base.index(start):base.index(end,base.index(start))]
    changed=actual[actual.index(start):actual.index(end,actual.index(start))]
    guard=changed.index("        // ArticleViewer supplies a SpannableString")
    after=changed.index("        final char[] chars = new char[text.length()];",guard)
    helper=changed.index("    private static String maskImmutableDiff")
    assert changed[:guard]+changed[after:helper]==original
    pkg="package org.telegram.ui.Components;\nimport java.util.Arrays;\nimport android.text.SpannableString;\n"
    env=os.environ.copy();env["PATH"]=str(REPO.parent/"Yumigram-Rust-Toolchain/bin")+os.pathsep+env["PATH"]
    headers=Path(os.environ.get("JNI_HEADERS",str(REPO.parent/"Yumigram-Rust-Toolchain/jni-headers")))
    javac=shutil.which("javac") or str(REPO.parent/"Yumior-qa-sdk/bin/javac")
    android=REPO.parent/"Yumior-qa-sdk/android-36/android.jar"
    with tempfile.TemporaryDirectory(prefix="r6-diff-") as raw:
        d=Path(raw)
        (d/"LegacyMarkdownParser.java").write_text(pkg+"class LegacyMarkdownParser{\n"+original+"\n}\n")
        (d/"MarkdownParser.java").write_text(pkg+"class MarkdownParser{\n"+changed+"\n}\n")
        (d/"SpannableString.java").write_text("""package android.text;
public class SpannableString implements CharSequence {
    private final String text;
    public SpannableString(CharSequence s){text=s.toString();}
    public int length(){return text.length();}
    public char charAt(int i){return text.charAt(i);}
    public CharSequence subSequence(int a,int b){return text.substring(a,b);}
    public String toString(){return text;}
}
""")
        shutil.copy(HERE/"DiffMaskTest.java",d)
        run([javac,"-source","17","-target","17","-cp",str(android),"-d",str(d),*map(str,d.glob("*.java"))])
        print("API36 scoped exact source + immutable sequence fixture compile PASS",flush=True)
        archive=d/"native.a";so=d/"native.so"
        run(["rustc","--edition=2024","-O","-C","panic=abort","--crate-type","staticlib",str(HERE/"benchmark_ffi.rs"),"-o",str(archive)],env=env)
        run(["cc","-O2","-Wall","-Wextra","-Werror","-shared","-fPIC","-I",str(headers),"-I",str(headers/"linux"),str(HERE/"benchmark_jni.c"),str(archive),"-ldl","-lm","-lpthread","-o",str(so)])
        run(["java","-Xms128m","-Xmx256m","-XX:+UseSerialGC","-cp",str(d),"org.telegram.ui.Components.DiffMaskTest",str(so)])
        print("Exact original Java mask source SHA256",hashlib.sha256(original.encode()).hexdigest())
if __name__=="__main__":main()
