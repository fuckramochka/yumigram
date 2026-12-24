#!/usr/bin/env python3
"""Execute the actual gift-light arc math with a synthetic draw recorder; no GPU."""
from pathlib import Path
import subprocess,sys,tempfile
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
java=root/'TMessagesProj/src/main/java/org/telegram'
src=(java/'ui/Stars/ProfileGiftsView.java').read_text()
util=(java/'messenger/AndroidUtilities.java').read_text()
def block(s,at):
    a=s.index('{',at); i=a+1; d=1
    while d:
        d+=(s[i]=='{')-(s[i]=='}');i+=1
    return s[a:i]
at=src.index('private void drawGiftLightOnCircle(')
method=src[at:src.index('{',at)]+block(src,at)
dp_float=block(util,util.index('public static float dpf2(float value)'))
assert 'supportsProfileGiftOrbits()' in block(src,src.index('private void drawProfileGiftLightOverlay('))
harness=r'''
class Canvas { }
class Paint{
 enum Style{STROKE} enum Cap{ROUND}
 void setStyle(Style x){} void setStrokeCap(Cap x){}
}
class Utilities{static float clamp01(float f){return Math.max(0f,Math.min(1f,f));}}
class GiftLightCheck{
 static int checks;
 static float density=1f;
 final Paint profileGiftLightPaint=new Paint();
 int draws;
 float wash,rim,angle,arcRadius;
 static float dpf2(float value) DPF
 static int dp(float value){return (int)Math.ceil(density*value);}
 void drawGiftLightArc(Canvas canvas,float cx,float cy,float radius,float centerAngle,float halfAngle,int color,float intensity,float strokeWidth){
   if(draws==0) wash=intensity;else{rim=intensity;angle=halfAngle;arcRadius=radius;}
   draws++;
 }
 METHOD
 float go(float d, boolean avatar, float gap, float strength) {
   density=d; draws=0; wash=rim=angle=arcRadius=0;
   float shape=40*d,light=27*d;
   float distance=(light+(avatar?shape:0)+gap*d);
   drawGiftLightOnCircle(new Canvas(),0,0,shape,distance,0,light,0xff7a52c4,strength,avatar);
   return rim;
 }
 static void check(boolean ok,String label){checks++;if(!ok)throw new AssertionError(label);}
 public static void main(String[] args){
   GiftLightCheck q=new GiftLightCheck();
   for(boolean avatar:new boolean[]{true,false})
    for(float strength:new float[]{0f,.004f,.006f,.03f,.2f,.55f,1f,1.5f})
     for(int gap=0;gap<=135;gap+=3){
       float expected=(float)Math.exp(-gap/(avatar?24f:26f))*Utilities.clamp01(strength);
       boolean visible=strength>.005f&&(avatar||gap<130)&&expected>.006f;
       float initial=q.go(1f,avatar,gap,strength);
       for(float d:new float[]{1f,1.25f,1.5f,2f,2.625f,3f,3.5f,4f}) {
         float a=q.go(d,avatar,gap,strength);
         check(Math.abs(a-initial)<.00001f,"same dp gap density="+d+" gap="+gap+" avatar="+avatar+" expected rim "+initial+" got "+a);
         check(q.draws==(visible?2:0),"native visible threshold/cutoff preserved");
         if(visible){
           check(Math.abs(a-expected*1.8f)<.00001f,"native decay strength");
           check(Math.abs(q.wash-expected*.4f)<.00001f,"native wash ratio");
         }
       }
     }
   System.out.println("PASS "+checks+" source extracted density/visibility/arc-strength checks");
 }
}
'''.replace('DPF',dp_float).replace('METHOD',method)
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/'GiftLightCheck.java'; f.write_text(harness)
 subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',t,str(f)],check=True)
 subprocess.run(['java','-cp',t,'GiftLightCheck'],check=True)
