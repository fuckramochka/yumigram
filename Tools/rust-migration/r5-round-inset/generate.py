"""Exact old Java oracle and extracted real renderer InsetContour ownership."""
from pathlib import Path
import sys
src=Path(sys.argv[1]).read_text()
current=Path(sys.argv[2]).read_text()
helper=Path(sys.argv[3]).read_text()
out=Path(sys.argv[4]);out.mkdir(parents=True,exist_ok=True)
def method(text,sig):
    start=text.index(sig);end=text.index("{",start)+1;depth=1
    while depth:
        depth+=(text[end]=="{")-(text[end]=="}");end+=1
    return text[start:end]
original=method(src,"static void offsetInwards(")
dist=method(src,"private static float distanceToEdge(")
assert original==method(current,"static void offsetInwards(") and dist==method(current,"private static float distanceToEdge(")
start=original.index("        final int n")
second=original.index("        for (int i = 0; i < n; i++) {",original.index("scratch[i * 2 + 1] =",start)+1)
assert original[start:second] in helper
(out/"RoundInsetLegacy.java").write_text("package org.telegram.utils.roundvideo;final class RoundInsetLegacy {\nprivate static final int OFFSET_REACH=RoundVideoShapes.SAMPLES/8;\n"+original+"\n"+dist+"\n}\n")
(out/"Path.java").write_text("""package android.graphics; public class Path {
public final float[] xy=new float[1024];public int n,rewinds;public boolean closed;
public void rewind(){n=0;rewinds++;closed=false;}
public void moveTo(float x,float y){lineTo(x,y);}
public void lineTo(float x,float y){xy[n++]=x;xy[n++]=y;}
public void quadTo(float x,float y,float a,float b){} public void close(){closed=true;}}
""")
inset=method(current,"private static final class InsetContour")
path=method(current,"static void toPath(")
(out/"RoundInsetOwnerAudit.java").write_text(r'''
package org.telegram.utils.roundvideo;
import java.util.Arrays;
import android.graphics.Path;
final class BuildConfig {static boolean YUMI_CORE_QA_EXPERIMENT;}
public final class RoundInsetOwnerAudit {
    INSET
    TOPATH
    static void offsetInwards(float[] edge,float cx,float cy,float inset,float[] scratch,float[] out){
        RoundInsetLegacy.offsetInwards(edge,cx,cy,inset,scratch,out);
    }
    private static long checks;
    static void verify(InsetContour inset,float[] weights,float x,float y,float size,float amount) {
        float[] edge=new float[1024],scratch=new float[1024],out=new float[1024];
        float cx=x+size/2,cy=y+size/2;
        if(amount<=0||size<=2*amount)RoundVideoShapes.contour(weights,cx,cy,Math.max(0,size-2*amount),out);
        else {RoundVideoShapes.contour(weights,cx,cy,size,edge);RoundInsetLegacy.offsetInwards(edge,cx,cy,amount,scratch,out);}
        inset.update(weights,x,y,size,amount);
        if(!inset.path.closed||inset.path.n!=1024||!Arrays.equals(out,inset.points)||!Arrays.equals(out,inset.path.xy))
            throw new AssertionError("real owner contour/path mismatch");
        int rewinds=inset.path.rewinds;
        inset.update(weights.clone(),x,y,size,amount);
        if(inset.path.rewinds!=rewinds)throw new AssertionError("identical geometry rebuilt");
        checks+=2048;
    }
    public static void main(String[]args) {
        if(args.length>0)System.load(args[0]);
        for(boolean qa:new boolean[]{false,true}){
            BuildConfig.YUMI_CORE_QA_EXPERIMENT=qa;
            var shadow=new InsetContour();var track=new InsetContour();
            if((shadow.nativeInset!=null)!=qa||(track.nativeInset!=null)!=qa||qa&&shadow.nativeInset==track.nativeInset)
                throw new AssertionError("QA/owner gate");
            for(int i=0;i<90;i++){
                float t=i/89f;float[] weights={1-t,t,0,0};
                float x=100+i*.5f,y=200-i*.5f,size=300+i,amount=2+i*.04f;
                verify(shadow,weights,x,y,size,amount);
                verify(track,weights,x,y,size,amount+4);
                if(i%10==0)verify(track,weights,x,y,10,10); // no inset kernel branch
            }
        }
        System.out.println("PASS "+checks+" exact extracted InsetContour geometry/path and cache-coordinate checks");
    }
}
'''.replace("INSET",inset).replace("TOPATH",path))
