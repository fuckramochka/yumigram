#!/usr/bin/env python3
"""Compare exact native waveform draw and fill methods with synthetic geometry/clock.
No real media, Android Canvas, GPU or frame-time measurements.
"""
from pathlib import Path
import subprocess
import tempfile
import sys

rel = Path("TMessagesProj/src/main/java/org/telegram/ui/Components/SeekBarWaveform.java")
candidate = (Path(sys.argv[1]) / rel).read_text()
baseline = (Path(sys.argv[2]) / rel).read_text() if len(sys.argv) > 2 else None
def method(source, signature):
    a = source.index(signature)
    b = source.index("{", a) + 1
    depth = 1
    while depth:
        depth += (source[b] == "{") - (source[b] == "}")
        b += 1
    return source[a:b]
fields = '''    private boolean settledPathValid;
    private int settledPathWidth, settledPathHeight;
    private int settledPathDensityBits, settledPathScaleBits;
    private boolean settledPathReverse;'''
key = '''        final boolean reverse = delegate != null && delegate.reverseWaveform();
        // Progress and loading change the fill, not the settled waveform geometry.
        final boolean settled = fromHeights == null && toHeights == null && heights != null
                && appearProgress == 1f && !exploding && explosionRate <= 0f;
        final int densityBits = Float.floatToRawIntBits(AndroidUtilities.density);
        final int scaleBits = Float.floatToRawIntBits(waveScaling);
        final boolean reusePath = settled && settledPathValid && path != null
                && settledPathWidth == width && settledPathHeight == height
                && settledPathDensityBits == densityBits && settledPathScaleBits == scaleBits
                && settledPathReverse == reverse;
'''
save = '''        settledPathValid = settled;
        if (settled) {
            settledPathWidth = width;
            settledPathHeight = height;
            settledPathDensityBits = densityBits;
            settledPathScaleBits = scaleBits;
            settledPathReverse = reverse;
        }

'''
assert candidate.count(fields)==candidate.count(key)==candidate.count(save)==1
legacy = candidate.replace(fields+"\n","").replace(key,"").replace(save,"").replace("        settledPathValid = false;\n        waveformBytes", "        waveformBytes").replace("            settledPathValid = false;\n            heights", "            heights").replace("} else if (!reusePath) {\n            path.reset();","} else {\n            path.reset();").replace("        if (fromHeights != null && toHeights != null) {\n            float t", "        final boolean reverse = delegate != null && delegate.reverseWaveform();\n        if (fromHeights != null && toHeights != null) {\n            float t").replace("} else if (heights != null && !reusePath) {","} else if (heights != null) {")
assert baseline is None or baseline == legacy, "Exact pre-O11 source differs outside approved change"
sigs = ["public void setWaveform(", "public void setSize(int w, int h, int fromW", "private float[] calculateHeights(", "private float barStepPx(", "private float barWidthPx(", "public void draw(Canvas canvas, View parentView)", "private void drawFill(", "private void addBar(", "public void setWaveScaling(", "public void setSent(", "public void setLoading("]
def methods(source):
    return "\n".join(method(source,sig) for sig in sigs)
for sig in ["private float[] calculateHeights(", "private void addBar(", "private void drawFill(", "public void setSent(", "public void setLoading("]:
    assert method(candidate,sig)==method(legacy,sig)
java=r'''
import java.util.*;
class WaveformFixture {
 static int tests, bars, resets;
 static void check(boolean b,String m){tests++;if(!b)throw new AssertionError(m);}
 static String floats(float... f){StringBuilder b=new StringBuilder();for(float v:f)b.append(Integer.toHexString(Float.floatToRawIntBits(v))).append(',');return b.toString();}
 static int dp(float v){return v==0?0:(int)Math.ceil(AndroidUtilities.density*v);}
 static class AndroidUtilities {
   static float density=1; static RectF rectTmp=new RectF();
   static float dpf2(float v){return v==0?0:density*v;}
   static float lerp(float a,float b,float t){return a+(b-a)*t;}
 }
 static class MathUtils {
   static int clamp(int x,int a,int b){return Math.max(a,Math.min(b,x));}
   static float clamp(float x,float a,float b){return Math.max(a,Math.min(b,x));}
 }
 static class RectF {float a,b,c,d;void set(float a,float b,float c,float d){this.a=a;this.b=b;this.c=c;this.d=d;}String trace(){return floats(a,b,c,d);}}
 static class Path {enum Direction{CW};List<String> list=new ArrayList<>();
    void reset(){list.clear();resets++;}
    void addRoundRect(RectF r,float a,float b,Direction dir){list.add(r.trace()+floats(a,b)+dir);bars++;}
 }
 static class Paint {static final int ANTI_ALIAS_FLAG=1;int color,alpha=255;String shader="";
    Paint(){} Paint(int f){} void setColor(int c){color=c;alpha=(c>>>24);}
    int getColor(){return color;}int getAlpha(){return alpha;}
    void setAlpha(int a){alpha=a;}void setShader(LinearGradient g){shader=g.trace;}
    String trace(){return color+":"+alpha+":"+shader;}
 }
 static class LinearGradient {String trace;
    LinearGradient(float a,float b,float c,float d,int[] x,float[] y,Shader.TileMode t){trace=floats(a,b,c,d)+Arrays.toString(x)+Arrays.toString(y)+t;}
 }
 static class Shader {enum TileMode{CLAMP}}
 static class ColorUtils {static int blendARGB(int a,int b,float f){return (int)(a*(1-f)+b*f);}}
 static class Canvas {List<String> trace=new ArrayList<>();
    void save(){trace.add("save");}void restore(){trace.add("restore");}
    void clipPath(Path p){trace.add("clip"+p.list);}
    void clipRect(float a,float b,float c,float d){trace.add("clipRect"+floats(a,b,c,d));}
    void drawRect(float a,float b,float c,float d,Paint p){trace.add("rect"+floats(a,b,c,d)+p.trace());}
    void translate(float x,float y){trace.add("translate"+floats(x,y));}
 }
 static class View {int invalidates;void invalidate(){invalidates++;}}
 static class AnimatedFloat {float value=1;int calls;void setParent(View v){}float get(){return value;}float set(float v){calls++;return value;}void set(float v,boolean f){value=v;}}
 static class MessageObject {boolean unread,out;boolean isContentUnread(){return unread;} boolean isOut(){return out;}}
 static class MediaController {static final MediaController instance=new MediaController();static boolean playing;static MediaController getInstance(){return instance;}boolean isPlayingMessage(MessageObject m){return playing;}}
 static class SystemClock {static long tick;static long elapsedRealtime(){return tick;}}
 static class SeekBar {static class SeekBarDelegate{boolean reverse,allow=true;boolean reverseWaveform(){return reverse;}boolean isSeekBarDragAllowed(){return allow;}}}
 static class Particles {String area;int color;Particles(int c,Runnable r){}Particles setColor(int c){color=c;return this;}Particles setEmitArea(RectF a){area=a==null?"null":a.trace();return this;}void draw(Canvas c,float rate){c.trace.add("particles:"+color+":"+area+":"+floats(rate));}}
'''
common=r'''
    int width,height,fromWidth,toWidth,innerColor=0xff112233,outerColor=0xff445566,selectedColor=0xff776655;
    boolean selected,isUnread,loading,exploding;float progress,alpha=1,clearProgress=1,explodeProgress,explosionRate,waveScaling=1;
    float barStepDp=3,barWidthDp=2; float loadingPaintWidth;
    int loadingPaintColor1,loadingPaintColor2;long loadingStart;
    byte[] waveformBytes;float[] heights,fromHeights,toHeights;
    SeekBar.SeekBarDelegate delegate=new SeekBar.SeekBarDelegate();
    View parentView=new View(); MessageObject messageObject=new MessageObject();
    AnimatedFloat appearFloat=new AnimatedFloat(),loadingFloat=new AnimatedFloat();
    Path path,alphaPath;Particles particles;Paint loadingPaint,paintInner=new Paint(),paintOuter=new Paint();
    void invalidate(){parentView.invalidate();}
'''
java+="static class Old{"+common+methods(legacy)+"}\nstatic class New{"+common+fields+methods(candidate)+"}\n"
java+=r'''
 static Old a;static New b;static void init(){a=new Old();b=new New();}
 static void size(int w,int h,int from,int to){a.setSize(w,h,from,to);b.setSize(w,h,from,to);}
 static void data(byte[] v){a.setWaveform(v);b.setWaveform(v);}
 static void scale(float v){a.setWaveScaling(v);b.setWaveScaling(v);}
 static int beforeOld,beforeNew;
 static void frame(String why, boolean expectReuse){
    Canvas x=new Canvas(),y=new Canvas();int c0=bars; a.draw(x,a.parentView);int c1=bars; b.draw(y,b.parentView);
    beforeOld=c1-c0;beforeNew=bars-c1;
    check(x.trace.equals(y.trace),"trace "+why+" "+x.trace.size()+"/"+y.trace.size());
    check(a.parentView.invalidates==b.parentView.invalidates,"invalidate "+why);
    check(a.appearFloat.calls==b.appearFloat.calls&&a.loadingFloat.calls==b.loadingFloat.calls,"animation callbacks "+why);
    check(a.isUnread==b.isUnread&&Float.floatToRawIntBits(a.clearProgress)==Float.floatToRawIntBits(b.clearProgress),"fill state "+why);
    if(expectReuse)check(beforeOld>0&&beforeNew==0,"expected reuse "+why);
    else check(beforeOld==beforeNew,"native rebuild "+why);
 }
 static byte[] bytes(int seed){byte[] q=new byte[80];new Random(seed).nextBytes(q);return q;}
 public static void main(String[] args){
  long totalOld=0,totalNew=0;
  for(float density:new float[]{1,1.25f,2,2.75f,3,4})for(float[] style:new float[][]{{2.6f,1.7f},{3.7f,2.5f},{3f,2.2f},{3f,2f}}){
   init();AndroidUtilities.density=density;a.barStepDp=b.barStepDp=style[0];a.barWidthDp=b.barWidthDp=style[1];
   size(360,26,360,360);data(bytes(1));frame("cold",false);
   for(int i=0;i<150;i++){a.progress=b.progress=i/150f;a.messageObject.unread=b.messageObject.unread=i%3==0;
    a.selected=b.selected=(i%5==0);a.alpha=b.alpha=0.2f+0.8f*(i%10)/9f;
    a.loading=b.loading=(i%7<3);a.loadingFloat.value=b.loadingFloat.value=(i%7)/6f;MediaController.playing=i%2==0;SystemClock.tick=i*17;
    frame("steady progress/loading",true);totalOld+=beforeOld;totalNew+=beforeNew;
   }
   a.delegate.reverse=b.delegate.reverse=true;frame("reverse",false);frame("reverse stable",true);
   scale(.7f);frame("scaled",false);frame("scaled stable",true);
   AndroidUtilities.density=density+.125f;frame("density",false);frame("density stable",true);
   size(361,38,361,361);frame("size",false);frame("size stable",true);
   data(bytes(2));frame("new heights same length",false);frame("new stable",true);
   data(null);frame("empty",false);data(bytes(3));frame("reattach data",false);
   a.setSent();b.setSent(); for(int i=0;i<10;i++){a.appearFloat.value=b.appearFloat.value=i/10f;frame("appearance",false);}
   a.appearFloat.value=b.appearFloat.value=1;frame("appearance complete",false);frame("appearance stable",true);
   size(360,26,300,400);frame("interpolating",false);frame("interpolating again",false);
   size(360,26,360,360);frame("settled after interpolation",false);frame("stable after interpolation",true);
   a.exploding=b.exploding=true;a.explosionRate=b.explosionRate=.6f;a.explodeProgress=b.explodeProgress=.4f;frame("exploding",false);frame("exploding again",false);
   a.exploding=b.exploding=false;a.explosionRate=b.explosionRate=0;frame("after explosion",false);frame("settled after explosion",true);
   a.alpha=b.alpha=0;frame("invisible",false);a.alpha=b.alpha=1;frame("visible again",true);
  }
  System.out.println("PASS "+tests+" waveform clip/fill/animation/ownership checks; steady warm bar submissions "+totalOld+" -> "+totalNew);
 }
}
'''
with tempfile.TemporaryDirectory() as td:
    f=Path(td)/"WaveformFixture.java";f.write_text(java)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main",str(f)],check=True)
    subprocess.run(["java","-cp",td,"WaveformFixture"],check=True)
