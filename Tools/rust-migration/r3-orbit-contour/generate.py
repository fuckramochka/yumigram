"""Extract immutable baseline and exact current Stage path methods for host proof."""
from pathlib import Path
import sys

source = Path(sys.argv[1]).read_text()
stage = Path(sys.argv[2]).read_text()
out = Path(sys.argv[3])
out.mkdir(exist_ok=True, parents=True)
(out / "YumiorOrbitPhysicsBaseline.java").write_text(source.replace("YumiorOrbitPhysics","YumiorOrbitPhysicsBaseline"))

def method(text, sig):
    start=text.index(sig); end=text.index("{",start)+1; depth=1
    while depth:
        depth+=(text[end]=="{")-(text[end]=="}");end+=1
    return text[start:end]

draw=method(stage,"@Override protected void onDraw(Canvas canvas)")
assert "prepareFrameContourBatch();" in draw and "finally {" in draw and "batchReady = false;" in draw
assert draw.index("prepareFrameContourBatch();") < draw.index("for (int i : order) drawBody(canvas, i);")
methods="\n".join(method(stage,s) for s in ("void resizeOrder(", "private void prepareFrameContourBatch(", "private void buildPath("))
(out/"ContourStageAudit.java").write_text(r'''
package org.telegram.ui.Components.yumior;
import java.util.Arrays;
final class BuildConfig { static boolean YUMI_CORE_QA_EXPERIMENT; }
final class Path {
    final float[] xy=new float[98]; int n; boolean closed;
    void rewind(){n=0;closed=false;}
    void moveTo(float x,float y){lineTo(x,y);}
    void lineTo(float x,float y){xy[n++]=x;xy[n++]=y;}
    void close(){closed=true;}
}
public final class ContourStageAudit {
    YumiorOrbitPhysics physics;
    int selected;
    int[] order;
    float[] points=new float[98],batchPoints;
    boolean batchReady;
    int batchOutlineIndex;
    REPLACE
    private static int checks;
    void checkPath(int i,float extra){
        Path actual=new Path();float[] expected=new float[98];
        buildPath(i,extra,actual);physics.contour(i,extra,expected);
        if(!actual.closed||actual.n!=98||!Arrays.equals(actual.xy,expected))throw new AssertionError("actual Stage contour");
        checks+=98;
    }
    public static void main(String[]args){
        boolean linked=args.length>0;
        if(linked)System.load(args[0]);
        for(boolean qa:new boolean[]{false,true})for(int n:new int[]{1,4,6,7,12,64}){
            BuildConfig.YUMI_CORE_QA_EXPERIMENT=qa;
            var test=new ContourStageAudit();
            test.physics=new YumiorOrbitPhysics(n,0);
            // Renderer-selected index deliberately differs from model selection.
            test.selected=n-1;
            test.resizeOrder(n);
            boolean eligible=qa&&n>=7;
            if((test.batchPoints!=null)!=eligible)throw new AssertionError("QA/tiny-count gate");
            for(int frame=0;frame<30;frame++){
                test.physics.step(1f/60);
                test.prepareFrameContourBatch();
                if(test.batchReady!=(eligible&&linked))throw new AssertionError("batch capability");
                for(int i=0;i<n;i++)test.checkPath(i,0);
                test.checkPath(test.selected,.09f);
                test.checkPath(0,.15f);
                test.batchReady=false;
                test.physics.step(1f/60);
                test.checkPath(test.selected,.09f);
                test.selected=(test.selected+1)%n;
            }
            test.resizeOrder(0);
            if(test.batchPoints!=null||test.batchReady)throw new AssertionError("retired batch");
        }
        System.out.println("PASS "+checks+" exact extracted Stage path coordinates (synthetic Android Path)");
    }
}
'''.replace("REPLACE",methods))
