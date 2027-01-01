#!/usr/bin/env python3
"""Regression demonstration of incomplete STY1 structural validation."""
from pathlib import Path
import difflib,shutil,subprocess,tempfile
HERE=Path(__file__).resolve().parent;REPO=HERE.parents[2]
PIN="8990bf2";SOURCE="TMessagesProj/src/main/java/org/telegram/messenger/TextStyleRustBridge.java"
old=subprocess.check_output(["git","-C",str(REPO),"show",f"{PIN}:{SOURCE}"],text=True)
line="return decode(runs, rows, textLength, backend.project(rows));"
assert old.count(line)==1
new=old.replace(line,"""ArrayList<TextStyleSpan.TextStyleRun> candidate =
                    decode(runs, rows, textLength, backend.project(rows));
            // STY1 empty also represents a run-cap overflow. Never accept it
            // for non-empty source until the Java owner confirms that result.
            return candidate == null || candidate.isEmpty() ? null : candidate;""")
line="        int unionFlags = 0;"
assert new.count(line)==1
new=new.replace(line,"""        if (wire[1] > 0 && !coversSource(rows, wire)) return null;
"""+line)
pos=new.index("    static ArrayList<TextStyleSpan.TextStyleRun> decode(")
new=new[:pos]+(HERE/"style_coverage.java.inc").read_text()+new[pos:]
assert (REPO/SOURCE).read_text()==new,"Production guard diverged from tested isolated candidate"
(HERE/"style_coverage_proposal.patch").write_text("".join(difflib.unified_diff(old.splitlines(True),new.splitlines(True),fromfile="a/"+SOURCE,tofile="b/"+SOURCE)))
with tempfile.TemporaryDirectory(prefix="style-fallback-") as raw:
    d=Path(raw)
    (d/"TextStyleRustBridge.java").write_text(old)
    (d/"TextStyleRustBridgeCandidate.java").write_text(new.replace("TextStyleRustBridge","TextStyleRustBridgeCandidate"))
    (d/"BuildConfig.java").write_text("package org.telegram.messenger; final class BuildConfig{ static final boolean YUMI_CORE_QA_EXPERIMENT=true; }")
    (d/"TLRPC.java").write_text("package org.telegram.tgnet; public class TLRPC { public static class MessageEntity {} }")
    (d/"TextStyleSpan.java").write_text("package org.telegram.ui.Components; import org.telegram.tgnet.TLRPC; public class TextStyleSpan{public static class TextStyleRun {public int start,end,flags;public TLRPC.MessageEntity urlEntity;}}")
    shutil.copy(HERE/"StyleCoverageTest.java",d)
    javac=shutil.which("javac") or str(REPO.parent/"Yumior-qa-sdk/bin/javac")
    subprocess.run([javac,"-source","17","-target","17","-cp",str(REPO.parent/"Yumior-qa-sdk/android-36/android.jar"),"-d",str(d),*map(str,d.glob("*.java"))],check=True)
    subprocess.run(["java","-cp",str(d),"org.telegram.messenger.StyleCoverageTest"],check=True)
