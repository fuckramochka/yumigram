#!/usr/bin/env python3
"""Exact O11→O12 waveform progress/draw/fill parity and dead timer wake counts.
Synthetic waveform geometry and clocks only; no real media, device, GPU or FPS.
"""
from pathlib import Path
import subprocess
import tempfile
import sys
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
rel=Path('TMessagesProj/src/main/java/org/telegram/ui/Components/SeekBarWaveform.java')
candidate=(Path(sys.argv[2]) if len(sys.argv)>2 else root/rel).read_text()
def method(s,sig,start=0):
    i=s.index(sig,start);e=s.index('{',i)+1;d=1
    while d:
        d+=(s[e]=='{')-(s[e]=='}');e+=1
    return s[i:e]
assert 'clearProgress' not in candidate
legacy=candidate.replace('    private boolean isUnread;','    private float clearProgress = 1f;\n    private boolean isUnread;',1)
legacy=legacy.replace('        this.progress = isUnread ? 1f : progress;\n        thumbX =','''        this.progress = isUnread ? 1f : progress;
        int currentThumbX = isUnread ? width : thumbX;
        if (animated && currentThumbX != 0 && progress == 0) {
            clearProgress = 0f;
        } else if (!animated) {
            clearProgress = 1f;
        }
        thumbX =''',1)
legacy=legacy.replace('        float appearProgress = appearFloat.set(1f);','''        if (clearProgress != 1f) {
            clearProgress += 16 / 150f;
            if (clearProgress > 1f) {
                clearProgress = 1f;
            } else {
                parentView.invalidate();
            }
        }

        float appearProgress = appearFloat.set(1f);''',1)
if len(sys.argv)>3:
    assert legacy==Path(sys.argv[3]).read_text(),'exact O11 source outside unused timer differs'
cell=method((root/'TMessagesProj/src/main/java/org/telegram/ui/Cells/ChatMessageCell.java').read_text(),'public void updatePlayingMessageProgress()')
round_video=method(cell,'else if (isRoundVideo)')
document=method(cell,'else if (documentAttach != null)',cell.index(round_video)+len(round_video))
assert 'seekBarWaveform.setProgress(currentMessageObject.audioProgress, true);' in round_video and 'invalidate();' in round_video
assert 'seekBarWaveform.setProgress(currentMessageObject.audioProgress, true);' in document and 'needInvalidate = true;' in document and 'if (needInvalidate) {\n                invalidate();' in document
sigs=["public void setWaveform(", "public void setSize(int w, int h, int fromW","private float[] calculateHeights(","private float barStepPx(","private float barWidthPx(","public void draw(Canvas canvas, View parentView)","private void drawFill(","private void addBar(","public void setWaveScaling(","public void setSent(","public void setLoading(","public float getProgress()","public void setProgress(float progress)","public void setProgress(float progress, boolean animated)"]
def methods(src):return '\n'.join(method(src,sig) for sig in sigs)
for sig in sigs:
    if sig not in ("public void draw(Canvas canvas, View parentView)","public void setProgress(float progress, boolean animated)"):
        assert method(candidate,sig)==method(legacy,sig)
fields='    private boolean settledPathValid;\n    private int settledPathWidth, settledPathHeight;\n    private int settledPathDensityBits, settledPathScaleBits;\n    private boolean settledPathReverse;'
java='\nimport java.util.*;\nclass WaveformFixture {\n static int tests, bars, resets;\n static void check(boolean b,String m){tests++;if(!b)throw new AssertionError(m);}\n static String floats(float... f){StringBuilder b=new StringBuilder();for(float v:f)b.append(Integer.toHexString(Float.floatToRawIntBits(v))).append(\',\');return b.toString();}\n static int dp(float v){return v==0?0:(int)Math.ceil(AndroidUtilities.density*v);}\n static class AndroidUtilities {\n   static float density=1; static RectF rectTmp=new RectF();\n   static float dpf2(float v){return v==0?0:density*v;}\n   static float lerp(float a,float b,float t){return a+(b-a)*t;}\n }\n static class MathUtils {\n   static int clamp(int x,int a,int b){return Math.max(a,Math.min(b,x));}\n   static float clamp(float x,float a,float b){return Math.max(a,Math.min(b,x));}\n }\n static class RectF {float a,b,c,d;void set(float a,float b,float c,float d){this.a=a;this.b=b;this.c=c;this.d=d;}String trace(){return floats(a,b,c,d);}}\n static class Path {enum Direction{CW};List<String> list=new ArrayList<>();\n    void reset(){list.clear();resets++;}\n    void addRoundRect(RectF r,float a,float b,Direction dir){list.add(r.trace()+floats(a,b)+dir);bars++;}\n }\n static class Paint {static final int ANTI_ALIAS_FLAG=1;int color,alpha=255;String shader="";\n    Paint(){} Paint(int f){} void setColor(int c){color=c;alpha=(c>>>24);}\n    int getColor(){return color;}int getAlpha(){return alpha;}\n    void setAlpha(int a){alpha=a;}void setShader(LinearGradient g){shader=g.trace;}\n    String trace(){return color+":"+alpha+":"+shader;}\n }\n static class LinearGradient {String trace;\n    LinearGradient(float a,float b,float c,float d,int[] x,float[] y,Shader.TileMode t){trace=floats(a,b,c,d)+Arrays.toString(x)+Arrays.toString(y)+t;}\n }\n static class Shader {enum TileMode{CLAMP}}\n static class ColorUtils {static int blendARGB(int a,int b,float f){return (int)(a*(1-f)+b*f);}}\n static class Canvas {List<String> trace=new ArrayList<>();\n    void save(){trace.add("save");}void restore(){trace.add("restore");}\n    void clipPath(Path p){trace.add("clip"+p.list);}\n    void clipRect(float a,float b,float c,float d){trace.add("clipRect"+floats(a,b,c,d));}\n    void drawRect(float a,float b,float c,float d,Paint p){trace.add("rect"+floats(a,b,c,d)+p.trace());}\n    void translate(float x,float y){trace.add("translate"+floats(x,y));}\n }\n static class View {int invalidates;void invalidate(){invalidates++;}}\n static class AnimatedFloat {float value=1;int calls;void setParent(View v){}float get(){return value;}float set(float v){calls++;return value;}void set(float v,boolean f){value=v;}}\n static class MessageObject {boolean unread,out;boolean isContentUnread(){return unread;} boolean isOut(){return out;}}\n static class MediaController {static final MediaController instance=new MediaController();static boolean playing;static MediaController getInstance(){return instance;}boolean isPlayingMessage(MessageObject m){return playing;}}\n static class SystemClock {static long tick;static long elapsedRealtime(){return tick;}}\n static class SeekBar {static class SeekBarDelegate{boolean reverse,allow=true;boolean reverseWaveform(){return reverse;}boolean isSeekBarDragAllowed(){return allow;}}}\n static class Particles {String area;int color;Particles(int c,Runnable r){}Particles setColor(int c){color=c;return this;}Particles setEmitArea(RectF a){area=a==null?"null":a.trace();return this;}void draw(Canvas c,float rate){c.trace.add("particles:"+color+":"+area+":"+floats(rate));}}\n'
common='\n    int thumbX,width,height,fromWidth,toWidth,innerColor=0xff112233,outerColor=0xff445566,selectedColor=0xff776655;\n    boolean selected,isUnread,loading,exploding;float progress,alpha=1,explodeProgress,explosionRate,waveScaling=1;\n    float barStepDp=3,barWidthDp=2; float loadingPaintWidth;\n    int loadingPaintColor1,loadingPaintColor2;long loadingStart;\n    byte[] waveformBytes;float[] heights,fromHeights,toHeights;\n    SeekBar.SeekBarDelegate delegate=new SeekBar.SeekBarDelegate();\n    View parentView=new View(); MessageObject messageObject=new MessageObject();\n    AnimatedFloat appearFloat=new AnimatedFloat(),loadingFloat=new AnimatedFloat();\n    Path path,alphaPath;Particles particles;Paint loadingPaint,paintInner=new Paint(),paintOuter=new Paint();\n    void invalidate(){parentView.invalidate();}\n'
java+="static class Old{"+common+fields+"float clearProgress=1f;"+methods(legacy)+"}\nstatic class New{"+common+fields+methods(candidate)+"}\n"
java+=r'''
 static Old a;static New b;
 static void init(int w,int h,float density,float step,float bar){
   a=new Old();b=new New();AndroidUtilities.density=density;
   a.barStepDp=b.barStepDp=step;a.barWidthDp=b.barWidthDp=bar;
   a.setSize(w,h,w,w);b.setSize(w,h,w,w);
   byte[] bytes=new byte[80];new Random(1387).nextBytes(bytes);a.setWaveform(bytes);b.setWaveform(bytes);
   a.loadingFloat.value=b.loadingFloat.value=0; a.appearFloat.value=b.appearFloat.value=1;
 }
 static void getParity(String why){
   check(a.thumbX==b.thumbX,"thumb clamp "+why);
   check(Float.floatToRawIntBits(a.progress)==Float.floatToRawIntBits(b.progress),"native fill progress "+why);
   check(Float.floatToRawIntBits(a.getProgress())==Float.floatToRawIntBits(b.getProgress()),"public seek progress "+why);
 }
 static void set(float progress,boolean animated){
   a.setProgress(progress,animated);b.setProgress(progress,animated);getParity("set");
 }
 static List<String> traceOld(){Canvas c=new Canvas();a.draw(c,a.parentView);return c.trace;}
 static List<String> traceNew(){Canvas c=new Canvas();b.draw(c,b.parentView);return c.trace;}
 static int steadyOld,steadyNew;
 static void reset(String caller,int w,int h,float density,float step,float bar){
   init(w,h,density,step,bar);
   a.messageObject.unread=b.messageObject.unread=false;
   set(.65f,true);check(traceOld().equals(traceNew()),"initial geometry "+caller);
   a.parentView.invalidates=b.parentView.invalidates=0;
   set(0,true);check(a.clearProgress==0f&&a.thumbX==0,"old clear timer armed "+caller);
   // Both real ChatMessageCell caller branches invalidate once after setProgress.
   a.parentView.invalidate();b.parentView.invalidate();
   List<String> first=null;int oldFrames=0;
   while(true){
      int before=a.parentView.invalidates;List<String> draw=traceOld();oldFrames++;
      if(first==null)first=draw;else check(first.equals(draw),"old dead timer draws bit-identical "+caller);
      if(a.parentView.invalidates==before)break;
      check(oldFrames<20,"bounded old timer");
   }
   int before=b.parentView.invalidates;List<String> fresh=traceNew();
   check(first.equals(fresh),"new first frame identical "+caller);
   check(b.parentView.invalidates==before,"new does not wake after identical first draw "+caller);
   check(oldFrames==10&&a.parentView.invalidates==10&&b.parentView.invalidates==1,"first native wake retained, old9 redundant removed "+caller);
   steadyOld+=a.parentView.invalidates-1;steadyNew+=b.parentView.invalidates-1;
   getParity(caller);
 }
 public static void main(String[] args){
   for(float density:new float[]{1,1.25f,2,2.75f,3,4})for(float[] style:new float[][]{{2.6f,1.7f},{3.7f,2.5f},{3f,2.2f},{3f,2f}}){
      reset("voice/document",360,26,density,style[0],style[1]);
      reset("round-video",220,40,density,style[0],style[1]);
      for(int width:new int[]{0,1,100,360}){
         init(width,26,density,style[0],style[1]);
         for(boolean unread:new boolean[]{false,true})for(boolean allowed:new boolean[]{false,true}){
           a.isUnread=b.isUnread=unread;a.delegate.allow=b.delegate.allow=allowed;
           for(float p:new float[]{0,-.5f,.01f,.5f,1,1.5f,Float.NaN,Float.POSITIVE_INFINITY,Float.NEGATIVE_INFINITY}){
              for(boolean anim:new boolean[]{false,true})set(p,anim);
              a.setProgress(p);b.setProgress(p);getParity("public default");
           }
         }
      }
   }
   // Non-timer animations, loading and clipping remain active and trace-identical.
   init(360,28,2,3,2);
   a.setSent();b.setSent();
   a.appearFloat.value=b.appearFloat.value=.5f;
   set(.5f,false);check(traceOld().equals(traceNew()),"appearance unchanged");
   a.appearFloat.value=b.appearFloat.value=1;
   a.setLoading(true);b.setLoading(true);a.loadingFloat.value=b.loadingFloat.value=.7f;
   SystemClock.tick=121;
   int oldWake=a.parentView.invalidates,newWake=b.parentView.invalidates;
   check(traceOld().equals(traceNew()),"loading gradient and alpha unchanged");
   check(a.parentView.invalidates-oldWake==b.parentView.invalidates-newWake&&b.parentView.invalidates>newWake,"native loading animation still invalidates");
   a.loadingFloat.value=b.loadingFloat.value=0;
   a.exploding=b.exploding=true;a.explosionRate=b.explosionRate=.5f;a.explodeProgress=b.explodeProgress=.4f;
   check(traceOld().equals(traceNew()),"explosion trace unchanged");
   a.exploding=b.exploding=false;a.explosionRate=b.explosionRate=0;
   a.setSize(350,28,300,400);b.setSize(350,28,300,400);
   check(traceOld().equals(traceNew()),"interpolating geometry unchanged");
   System.out.printf("PASS %d exact progress/fill/first-wake/other-animation assertions; %d synthetic redundant reset wake requests -> %d (48 resets)%n",tests,steadyOld,steadyNew);
 }
}
'''
with tempfile.TemporaryDirectory() as td:
    f=Path(td)/'WaveformFixture.java';f.write_text(java)
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main',str(f)],check=True)
    subprocess.run(['java','-cp',td,'WaveformFixture'],check=True)
