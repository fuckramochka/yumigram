#!/usr/bin/env python3
"""Exact fallback action tint regression: colored material is independent of previous peer."""
from pathlib import Path
import subprocess
import tempfile
import sys

root=Path(__file__).resolve().parents[2]
src=(root/"TMessagesProj/src/main/java/org/telegram/ui/Components/ProfileActionsView.java").read_text()
if len(sys.argv)>1:
    src=Path(sys.argv[1]).read_text()

def method(signature):
    start=src.index(signature)
    end=src.index("{",start)+1
    depth=1
    while depth:
        depth+=(src[end]=="{")-(src[end]=="}")
        end+=1
    return src[start:end]

methods="\n".join(method(x) for x in (
    "public void setActionsColor(int color, boolean hasColorById)",
    "private void createColorShader()",
))
assert "paint.setColor(Color.BLACK);\n        paint.setAlpha(40);" in src
# Exact fallback draw calculations, not a guessed compositor.
start=src.index("            int wasAlpha = paint.getAlpha();")
glass=src[src.rindex("            if (glassFactory != null) {",0,start):start]
assert "drawGlass(canvas," in glass and "continue;" in glass
end=src.index("            if (profileV2) {",start)
draw=src[start:end]
harness=r"""
class ActionUnderlayCheck {
  static class Color {static final int TRANSPARENT=0,BLACK=0xff000000,WHITE=0xffffffff;}
  static class Theme {
     static int multAlpha(int color,float alpha){return color&0xffffff | Math.round((color>>>24)*alpha)<<24;}
  }
  static class Shader {enum TileMode {CLAMP}}
  static class RadialGradient extends Shader {
     int from,to;
     float cx,cy,r;
     RadialGradient(float x,float y,float r,int a,int b,TileMode mode){cx=x;cy=y;this.r=r;from=a;to=b;}
     void setLocalMatrix(Matrix m){}
  }
  static class Matrix {void setTranslate(float x,float y){}}
  static class Paint {
     int color=Color.BLACK,alpha=40;Shader shader;
     void setColor(int c){color=c;alpha=c>>>24;}
     void setAlpha(int a){alpha=a;}
     int getAlpha(){return alpha;}
     void setShader(Shader x){shader=x;}
     void setShadowLayer(float a,float b,float c,int d){}
  }
  static class RectF {float left,top;}
  static class AndroidUtilities {static RectF rectTmp=new RectF();}
  static class Canvas {
     int pass,firstColor,firstAlpha,lastAlpha; Shader lastShader;
     void drawRoundRect(RectF r,float a,float b,Paint p){
       if(pass++==0){firstColor=p.color;firstAlpha=p.alpha;}
       lastAlpha=p.alpha;lastShader=p.shader;
     }
  }
  static class Action {float alpha=1;float getAlpha(){return alpha;}}
  final float xpadding=14,targetHeight=60;
  int activeCount=3,color,width=360;
  boolean actionsColorInitialized,hasColorById,profileV2=true;
  Paint paint=new Paint(),shaderPaint=new Paint();
  Matrix matrix=new Matrix();
  RadialGradient radialGradient;
  int getMeasuredWidth(){return width;}float getItemWidth(){return 54;}float dp(int x){return x;}
  boolean isProfileV2(){return profileV2;}
  void checkPaints(){}void invalidate(){}
""" + methods + r"""
  Canvas fallback(float alphaFraction1) {
    Canvas canvas=new Canvas();Action action=new Action();float backgroundRadius=27f;
""" + draw + r"""
    return canvas;
  }
  static void check(boolean ok,String msg){if(!ok)throw new AssertionError(msg);}
  void compare(int former,boolean formerPeer,int current,float alpha) {
    ActionUnderlayCheck fresh=new ActionUnderlayCheck();
    fresh.setActionsColor(current,true);
    setActionsColor(former,formerPeer);
    setActionsColor(current,true);
    Canvas original=fresh.fallback(alpha),actual=fallback(alpha);
    check(original.firstColor==actual.firstColor && original.firstAlpha==actual.firstAlpha,
      "colored fallback underlay inherited prior material");
    check(original.lastAlpha==actual.lastAlpha,"gradient alpha must match");
    check(((RadialGradient)original.lastShader).from==((RadialGradient)actual.lastShader).from
       && ((RadialGradient)original.lastShader).to==((RadialGradient)actual.lastShader).to,"current peer gradient must match");
    check(paint.getAlpha()==40,"fallback paint alpha restored after draw");
  }
  public static void main(String[] args) {
    ActionUnderlayCheck c=new ActionUnderlayCheck();
    int colored=0x267f55be;
    c.compare(Color.WHITE,false,colored,1);
    c.compare(0xff112233,false,colored,.5f);
    c.compare(Color.TRANSPARENT,false,colored,.8f);
    c.compare(0x88443399,true,colored,.6f);
    c.setActionsColor(Color.WHITE,false);
    check(c.radialGradient==null && c.shaderPaint.shader==null && c.fallback(1).firstColor==Color.WHITE,"plain color resets gradient");
    c.width=0;
    c.setActionsColor(colored,true);
    check(c.paint.color==Color.BLACK && c.paint.getAlpha()==40,"premeasurement restores base");
    c.width=360;
    c.setActionsColor(colored,true);
    check(c.radialGradient!=null,"measured retry constructs gradient");
    // Preserve legacy behavior byte-for-byte, including initial constructor alpha.
    c.profileV2=false;
    c.setActionsColor(Color.WHITE,false);
    c.setActionsColor(0x66442299,true);
    check(c.fallback(1).firstColor==Color.WHITE && c.fallback(1).firstAlpha==25,"legacy path unchanged");
    System.out.println("PASS: exact V2 fallback material independent of old light/dark/transparent/peer state, gradient alpha, measured retry, legacy");
  }
}
"""
with tempfile.TemporaryDirectory() as temp:
    f=Path(temp)/"ActionUnderlayCheck.java";f.write_text(harness)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",temp,str(f)],check=True)
    subprocess.run(["java","-cp",temp,"ActionUnderlayCheck"],check=True)
