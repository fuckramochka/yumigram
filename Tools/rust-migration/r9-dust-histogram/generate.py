from pathlib import Path
import sys
src=Path(sys.argv[1]).read_text()
current=Path(sys.argv[2]).read_text()
start=src.index("    private static int vtLum(")
end=src.index("    private static int vtGroup(",start)
lum=src[start:end].replace("Color.red(c)","((c >> 16)&255)").replace("Color.green(c)","((c >> 8)&255)").replace("Color.blue(c)","(c&255)")
start=src.index("        int cand = 0;",src.index("private Animator createRecordCancelDust()"))
count_end=src.index("        if (cand == 0)",start)
sort_start=src.index("        final int[] sorted = new int[cand];",count_end)
sort_end=src.index("        if (vtDust == null)",sort_start)
assert "VoiceDustQuantiles.analyze(px, w, h, step)" in current
assert "final int[] edge = quantiles.edges();" in current
# The source pixel sampling/spawn code after the replaced quantile block
# must remain byte-for-byte unchanged through the end of this method.
def method(text):
    a=text.index("private Animator createRecordCancelDust()");b=text.index("{",a)+1;depth=1
    while depth:
        depth+=(text[b]=="{")-(text[b]=="}");b+=1
    return text[a:b]
old_tail=method(src).split("        if (vtDust == null)",1)[1]
new_tail=method(current).split("        if (vtDust == null)",1)[1]
assert old_tail==new_tail
Path(sys.argv[3]).write_text("package org.telegram.ui.Components;final class DustLegacy {\n"+lum
    +"static DustProof.Result analyze(int[] px,int w,int h,int step){\n"+src[start:count_end]
    +"if(cand==0)return new DustProof.Result(0,null);\n"+src[sort_start:sort_end]
    +"return new DustProof.Result(cand,edge);}\n}")
