#!/usr/bin/env python3
"""Extract actual ProfileGiftsView renderer decisions and Paint operations; no GPU/Android device."""
from pathlib import Path
import subprocess, sys, tempfile
root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
ui = root / 'TMessagesProj/src/main/java/org/telegram/ui'
source = (ui / 'Stars/ProfileGiftsView.java').read_text()
theme = (ui / 'ActionBar/Theme.java').read_text()
def block(source, at):
    start = source.index('{', at)
    depth = 1
    stop = start + 1
    while depth:
        depth += (source[stop] == '{') - (source[stop] == '}')
        stop += 1
    return source[start:stop]
draw = block(source, source.index('public void draw('))
# Only the exact expression and fallback drawing branch are tested.
select_at = draw.index('final Object candidateShader =')
select_end = draw.index('final RuntimeShader dropShader =', select_at)
select = draw[select_at:draw.index(';', select_end)+1]
fallback_at = draw.index('if (dropShader == null) {')
fallback = block(draw, fallback_at)
assert 'if (alpha <= 0.0f)' in draw and 'bounds.setEmpty();' in draw
assert 'dropShader != null && glassFactory != null' in draw
assert 'dropShader == null && glassFactory != null' in draw
assert 'dropShader == null && gradientPaint != null' in draw
assert draw.count('drawDropShader(canvas, dropShader,') == 2
assert fallback.count('canvas.drawCircle(') == 2
mult_alpha = block(theme, theme.index('public static int multAlpha(int color, float multiply)'))
harness = r'''
import java.util.ArrayList;
class Color {
  static final int WHITE = 0xffffffff;
  static int alpha(int color) { return color >>> 24; }
}
class MathUtils {
  static int clamp(int x,int a,int b){return Math.max(a,Math.min(x,b));}
}
class ColorUtils {
  static int setAlphaComponent(int color,int alpha){return (color & 0xffffff)|(alpha << 24);}
}
class Theme {
  static int multAlpha(int color,float multiply) MULT_ALPHA
}
class RuntimeShader {}
class Build { static class VERSION { static int SDK_INT; } }
class Paint {
  enum Style { FILL, STROKE }
  int color; Style style; float width;
  void setColor(int c){color=c;}
  void setAlpha(int a){color=(a<<24)|(color&0xffffff);}
  void setStyle(Style s){style=s;}
  void setStrokeWidth(float w){width=w;}
}
class Canvas {
  final boolean hardware;
  final ArrayList<Integer> colors=new ArrayList<>();
  final ArrayList<Paint.Style> styles=new ArrayList<>();
  Canvas(boolean hardware){this.hardware=hardware;}
  boolean isHardwareAccelerated(){return hardware;}
  void sample(Paint p){colors.add(p.color);styles.add(p.style);}
  void drawCircle(float x,float y,float radius,Paint p){sample(p);}
  void drawArc(float l,float t,float r,float b,float start,float sweep,boolean center,Paint p){sample(p);}
  void drawOval(float l,float t,float r,float b,Paint p){sample(p);}
}
class GiftRenderCheck {
  final Paint bubblePaint=new Paint();
  Object profileGiftDropShader;
  int color=0xff7a52c4;
  static int checks;
  static int dp(float n){return (int)Math.ceil(n);}
  Object getProfileGiftDropShader(Canvas canvas) {
    // The actual lazy resource policy is tested by check_profile_gift_shader_lifecycle.py.
    return Build.VERSION.SDK_INT>=33 && canvas.isHardwareAccelerated()?profileGiftDropShader:null;
  }
  RuntimeShader select(Canvas canvas) {
    final float dropRadius = 15f;
    SELECT
    return dropShader;
  }
  Canvas drawFallback(float alpha) {
    Canvas canvas=new Canvas(false);
    if(alpha<=0f) return canvas;
    final float gsz=dp(54);
    FALLBACK
    return canvas;
  }
  static void check(boolean ok,String label){checks++;if(!ok)throw new AssertionError(label);}
  void testShader(){
    Object shader=new RuntimeShader();
    for(int sdk:new int[]{21,32,33,34,36}){
      for(boolean hw:new boolean[]{false,true}){
        for(Object obj:new Object[]{null,new Object(),shader}){
          Build.VERSION.SDK_INT=sdk; profileGiftDropShader=obj;
          RuntimeShader actual=select(new Canvas(hw));
          check(actual==(sdk>=33&&hw&&obj==shader?shader:null),"path sdk="+sdk+" hw="+hw+" obj="+obj);
          check(profileGiftDropShader==obj,"software path must not discard the reusable shader");
        }
      }
    }
  }
  void testAlpha(){
    for(int i=0;i<=1000;i++){
      // Alternate low/high opacity to expose leaked paint state across calls.
      float alpha=(i%2==0?i/2:1000-i/2)/1000f;
      Canvas canvas=drawFallback(alpha);
      if(alpha==0){check(canvas.colors.isEmpty(),"zero alpha skip");continue;}
      check(canvas.colors.size()==5,"fallback primitive count preserved");
      int[] expected={
        Theme.multAlpha(color,.13f*alpha),
        Theme.multAlpha(Color.WHITE,.24f*alpha),
        Theme.multAlpha(Color.WHITE,.48f*alpha),
        Theme.multAlpha(Color.WHITE,.3f*alpha),
        Theme.multAlpha(0xFFB4F6FF,.12f*alpha)
      };
      for(int j=0;j<expected.length;j++){
        check(canvas.colors.get(j)==expected[j],"primitive "+j+" alpha="+alpha+" actual #"+Integer.toHexString(canvas.colors.get(j))+" expected #"+Integer.toHexString(expected[j]));
      }
      check(canvas.styles.get(0)==Paint.Style.FILL && canvas.styles.get(1)==Paint.Style.STROKE && canvas.styles.get(2)==Paint.Style.STROKE && canvas.styles.get(3)==Paint.Style.FILL && canvas.styles.get(4)==Paint.Style.FILL,"same native primitive paint styles");
    }
  }
  public static void main(String[] args) {
    GiftRenderCheck check=new GiftRenderCheck();
    switch(args[0]){
      case "shader":check.testShader();break;
      case "alpha":check.testAlpha();break;
      default:check.testShader();check.testAlpha();
    }
    System.out.println("PASS "+checks+" source-extracted fallback renderer checks (mode "+args[0]+")");
  }
}
'''.replace('MULT_ALPHA',mult_alpha).replace('SELECT',select).replace('FALLBACK',fallback)
with tempfile.TemporaryDirectory() as temp:
    f=Path(temp)/'GiftRenderCheck.java'; f.write_text(harness)
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-d',temp,str(f)],check=True)
    subprocess.run(['java','-cp',temp,'GiftRenderCheck',sys.argv[2] if len(sys.argv)>2 else 'all'],check=True)
