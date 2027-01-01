"""Extract exact old/current endpoint owner blocks, retaining Point ordering."""
from pathlib import Path
import sys
def extract(path):
    src=Path(path).read_text()
    start=src.index("        ArrayList<Point> leftPoints = new ArrayList<>();")
    end=src.index("        HashSet<Point> topBottomPointsSet",start)
    loop=src[start:end]
    ss=loop.index("        scaleFactor = Math.min(")
    se=loop.index("        );",ss)+len("        );\n")
    return loop[:ss]+loop[se:]
old=extract(sys.argv[1]).replace("bitmap.getWidth()","w").replace("bitmap.getHeight()","h")
new=extract(sys.argv[2]).replace("bitmap.getWidth()","width").replace("bitmap.getHeight()","height")
out=Path(sys.argv[3]);out.mkdir(exist_ok=True,parents=True)
(out/"StickerBoundaryLegacy.java").write_text("package org.telegram.ui.Components.Paint.Views;import java.util.*; final class StickerBoundaryLegacy {\n"
    +"record Point(int x,int y){Point(int x,int y,float scale){this((int)(x*scale),(int)(y*scale));}}\n"
    +"static List<List<Point>> scan(int[] pixels,int w,int h,float scaleFactor){\n"+old
    +"return List.of(leftPoints,rightPoints,topPoints,bottomPoints);}\n}")
(out/"StickerBoundaryCurrent.java").write_text("package org.telegram.ui.Components.Paint.Views;import java.util.*;import org.telegram.ui.Components.Paint.Views.StickerBoundaryLegacy.Point;\n"
    +"final class BuildConfig{static boolean YUMI_CORE_QA_EXPERIMENT;}\nfinal class StickerBoundaryCurrent {\n"
    +"static List<List<Point>> scan(int[] pixels,int width,int height,float scaleFactor,boolean qa){BuildConfig.YUMI_CORE_QA_EXPERIMENT=qa;\n"+new
    +"return List.of(leftPoints,rightPoints,topPoints,bottomPoints);}\n}")
