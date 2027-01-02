"""Extract the exact merged Stage contour methods and Y2 baseline for host proof."""
from pathlib import Path
import sys
source=Path(sys.argv[1]).read_text(); stage=Path(sys.argv[2]).read_text(); out=Path(sys.argv[3]);out.mkdir(exist_ok=True,parents=True)
(out/'YumiorOrbitPhysicsBaseline.java').write_text(source.replace('YumiorOrbitPhysics','YumiorOrbitPhysicsBaseline'))
def method(text,sig):
    start=text.index(sig); end=text.index('{',start)+1; depth=1
    while depth:
        depth+=(text[end]=='{')-(text[end]=='}');end+=1
    return text[start:end]
draw=method(stage,'private void drawLayer(')
assert 'prepareContourBatch(source, sourceSelected);' in draw and 'finally {' in draw and 'clearContourBatch();' in draw
assert draw.index('prepareContourBatch(source, sourceSelected);')<draw.index('for (int i : sourceOrder) drawBody')<draw.index('clearContourBatch();')
methods='\n'.join(method(stage,s) for s in ('void resizeOrder(', 'private void clearContourBatch(', 'private void prepareContourBatch(', 'private void buildPath('))
(out/'ContourStageAudit.java').write_text(r'''
package org.telegram.ui.Components.yumior;
import java.util.Arrays;
final class BuildConfig {static boolean YUMI_CORE_QA_EXPERIMENT;}
final class Path {
 final float[] xy=new float[98]; int n; boolean closed;
 void rewind(){n=0;closed=false;} void moveTo(float x,float y){lineTo(x,y);}
 void lineTo(float x,float y){xy[n++]=x;xy[n++]=y;} void close(){closed=true;}
}
public final class ContourStageAudit {
 YumiorOrbitPhysics physics,batchSource; int[] order; float[] points=new float[98],incomingBatch,outgoingBatch,batchPoints;
 int batchOutlineIndex=-1;
 REPLACE
 static long checks;
 void checkPath(YumiorOrbitPhysics model,int i,float extra){
  Path path=new Path();float[] expected=new float[98];buildPath(model,i,extra,path);model.contour(i,extra,expected);
  if(!path.closed||path.n!=98)throw new AssertionError("path shape");
  for(int k=0;k<98;k++){if(Float.floatToRawIntBits(path.xy[k])!=Float.floatToRawIntBits(expected[k]))throw new AssertionError("layer contour");checks++;}
 }
 public static void main(String[] args){
  boolean linked=args.length>0;if(linked)System.load(args[0]);
  for(boolean qa:new boolean[]{false,true})for(int n:new int[]{1,4,6,7,12,64})for(int m:new int[]{3,7,12}){
   BuildConfig.YUMI_CORE_QA_EXPERIMENT=qa;
   var test=new ContourStageAudit();test.physics=new YumiorOrbitPhysics(n,0);test.resizeOrder(n);
   var outgoing=new YumiorOrbitPhysics(m,m-1);
   for(int frame=0;frame<15;frame++){
    test.physics.step(1f/60);outgoing.step(1f/90);
    for(var model:new YumiorOrbitPhysics[]{outgoing,test.physics}){
     int selected=(frame+model.count()-1)%model.count();test.prepareContourBatch(model,selected);
     if((test.batchSource==model)!=(qa&&linked&&model.count()>=7))throw new AssertionError("QA admission");
     for(int i=0;i<model.count();i++)test.checkPath(model,i,0);
     test.checkPath(model,selected,.09f);test.checkPath(model,0,.10f);
     var other=model==outgoing?test.physics:outgoing;test.checkPath(other,0,0);test.checkPath(other,0,.09f);
     test.clearContourBatch();if(test.batchSource!=null||test.batchPoints!=null||test.batchOutlineIndex!=-1)throw new AssertionError("batch retirement");
     model.step(1f/120);test.checkPath(model,selected,.09f);
    }
   }
   test.resizeOrder(0);if(test.incomingBatch!=null||test.batchSource!=null)throw new AssertionError("resize cleanup");
  }
  System.out.println("PASS "+checks+" exact current/retiring layer path coordinates (synthetic Android Path)");
 }
}
'''.replace('REPLACE',methods))
