#!/usr/bin/env python3
"""Host geometry: actual Path commands recorded, not Android rendering."""
from pathlib import Path
import subprocess, tempfile, sys
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
pkg=root/"TMessagesProj/src/main/java/org/telegram/ui/Components/yumior"
assert "int edge = tokens.seam;" in (pkg/"YumiorStyle.java").read_text()
assert "Math.min(dp(1), bounds.height() * .025f)" in (pkg/"YumiorStyle.java").read_text()
with tempfile.TemporaryDirectory() as tmp:
 d=Path(tmp)
 def put(path,s):
  f=d/path;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(s);return str(f)
 rect=put("android/graphics/RectF.java",'''package android.graphics;
public class RectF{public float left,top,right,bottom;public RectF(float a,float b,float c,float d){left=a;top=b;right=c;bottom=d;}public float width(){return right-left;}public float height(){return bottom-top;}public boolean isEmpty(){return width()<=0||height()<=0;}}''')
 path=put("android/graphics/Path.java",'''package android.graphics;import java.util.*;
public class Path{public List<Float> coords=new ArrayList<>();public List<Float> ends=new ArrayList<>();public boolean closed;
 public void reset(){coords.clear();ends.clear();closed=false;}
 private void p(float...v){for(float f:v)coords.add(f);}
 public void moveTo(float x,float y){p(x,y);}public void lineTo(float x,float y){p(x,y);}
 public void cubicTo(float a,float b,float c,float d,float e,float f){p(a,b,c,d,e,f);ends.add(e);ends.add(f);}
 public void close(){closed=true;}
}''')
 test=put("Test.java",'''import android.graphics.*;import org.telegram.ui.Components.yumior.*;
public class Test {
 static int checks;static void ok(boolean b){checks++;if(!b)throw new AssertionError();}
 static void close(float a,float b){ok(Math.abs(a-b)<.001f);}
 public static void main(String[] args){
  for(int width:new int[]{1,48,240,320,390,600,1280})for(int height:new int[]{1,20,40,44,52,64,120,600})
   for(int mode:new int[]{YumiorGeometry.HUB,YumiorGeometry.DETAIL}){
    RectF r=new RectF(11,13,11+width,13+height);Path l=new Path(),m=new Path();
    YumiorGeometry.heroPath(l,r,mode,false);YumiorGeometry.heroPath(m,r,mode,true);
    ok(l.closed&&m.closed);ok(l.coords.size()==m.coords.size());
    for(int i=0;i<l.coords.size();i+=2){float x=l.coords.get(i),y=l.coords.get(i+1);
     ok(x>=r.left-.001&&x<=r.right+.001&&y>=r.top-.001&&y<=r.bottom+.001);
     close(x+m.coords.get(i),r.left+r.right);close(y,m.coords.get(i+1));}
    float wave=Math.min((mode==YumiorGeometry.HUB?.50f:.55f)*height,width*(mode==YumiorGeometry.HUB?.13f:.11f));float base=r.bottom-wave;
    if(mode==YumiorGeometry.HUB){
      close(l.ends.get(0),r.left+width*.20f);close(l.ends.get(1),base+wave*.20f);
      close(l.ends.get(2),r.left+width*.36f);close(l.ends.get(3),base+wave*.98f);
      close(l.ends.get(4),r.left+width*.50f);close(l.ends.get(5),base+wave*.30f);
      close(l.ends.get(8),r.left+width*.81f);close(l.ends.get(9),base+wave*.14f);
    }else{close(l.ends.get(2),r.left+width*.53f);close(l.ends.get(3),base+wave*.94f);}
    YumiorGeometry.heroPath(l,new RectF(0,0,0,0),mode,false);ok(l.coords.isEmpty()&&!l.closed);
   }
  // Exact T5 dedicated seam sizes: ~24dp for both, thin edge.
  close(Math.min(48*.50f,390*.13f),24f);close(Math.min(44*.55f,390*.11f),24.2f);
  System.out.println("PASS "+checks+" smooth seam assertions: fixed-slot crests/soft valley, width caps, bounded coordinates, RTL, empty reuse.");
 }
}''')
 subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",str(d),rect,path,test,str(pkg/"YumiorGeometry.java")],check=True)
 subprocess.run(["java","-cp",str(d),"Test"],check=True)
