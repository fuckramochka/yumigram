#!/usr/bin/env python3
"""Exact backdrop/card/corner rendering methods with synthetic native lighting model, no media."""
from pathlib import Path
import subprocess
import tempfile
import sys
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
ui=root/"TMessagesProj/src/main/java/org/telegram/ui"
source=(ui/"ProfileActivity.java").read_text()
def extract(name, text=source):
    start=text.index(name)
    end=text.index("{",start)+1
    d=1
    while d:
        ch=text[end]
        d+=(ch=="{")-(ch=="}")
        end+=1
    return text[start:end]
methods="\n".join(extract(sig) for sig in (
    "private void drawProfileV2ListBackground(",
    "private void drawProfileV2HeaderBackground(",
    "private void updateProfileV2Gradients(",
    "private static boolean isProfileV2CardOutsideGradient(",
    "private int getProfileV2CardColor(",
    "private int computeProfileV2CardColor(",
    "private double linearRgb(",
    "private int cardChannel(",
    "private int getProfileV2BackgroundColorAtScreenY(",
    "private int getProfileV2RawBackgroundColorAtScreenY(",
    "private static float[] createProfileV2CardStops(",
))
if "private int getProfileV2NightDimMultiplier()" in source:
    methods+="\n"+"\n".join(extract(sig) for sig in (
        "private int getProfileV2NightDimMultiplier()",
        "private static int applyProfileV2BackdropDim(",
        "private static final class ProfileV2NightFilters",
        "private ColorFilter getProfileV2BackdropNightFilter()",
    ))
mask=(ui/"ProfileV2CornerMask.java").read_text()
mask=mask[mask.index("final class ProfileV2CornerMask"):]
# Test real exact callback, code names adjusted only for inherited stub fields.
corner=extract("protected boolean drawBitmapSectionCornerBackground(")
card=extract("public void drawBackgroundRect(Canvas canvas, RectF rect, float topRadius, float bottomRadius, float alpha)",source)
# The actual legacy fallback delegates to RecyclerListView instance method.
harness=r"""
package org.telegram.ui;
import java.util.*;
class Color {
 static final int BLACK=0xff000000,WHITE=0xffffffff;
 static int red(int c){return c>>>16&255;} static int green(int c){return c>>>8&255;} static int blue(int c){return c&255;}
 static int rgb(int r,int g,int b){return 0xff000000|(r<<16)|(g<<8)|b;}
}
class ColorUtils {
 static int blendARGB(int a,int b,float t){return Color.rgb((int)(Color.red(a)*(1-t)+Color.red(b)*t),(int)(Color.green(a)*(1-t)+Color.green(b)*t),(int)(Color.blue(a)*(1-t)+Color.blue(b)*t));}
}
class SparseIntArray {
 TreeMap<Integer,Integer> entries=new TreeMap<>(); int cursor;
 int indexOfKey(int k){cursor=k;return entries.containsKey(k)?0:-1;}
 int valueAt(int i){return entries.get(cursor);} int size(){return entries.size();}
 void put(int k,int v){entries.put(k,v);} void clear(){entries.clear();}
}
class ColorFilter {
 int apply(int c){return c;}
}
class LightingColorFilter extends ColorFilter {
 static int allocations;
 final int mul,add;
 LightingColorFilter(int mul,int add){this.mul=mul;this.add=add;allocations++;}
 int apply(int c){
  int out=c&0xff000000;
  for(int shift:new int[]{16,8,0}){
   float old=(c>>>shift)&255, multiplier=((mul>>>shift)&255)/255f;
   out|=(Math.min(255,Math.round(old*multiplier)+((add>>>shift)&255)))<<shift;
  }
  return out;
 }
}
class Shader {enum TileMode {CLAMP}}
class LinearGradient extends Shader {
 static int allocations;
 float top,bottom; int[] colors;float[] stops;
 LinearGradient(float a,float b,float c,float d,int[] col,float[] stops,TileMode mode){
  top=b;bottom=d;colors=col.clone();this.stops=stops.clone();allocations++;
 }
 int sample(float y){
  float t=Math.max(0,Math.min(1,(y-top)/(bottom-top)));
  for(int i=1;i<stops.length;i++)if(t<=stops[i])return ColorUtils.blendARGB(colors[i-1],colors[i],(t-stops[i-1])/(stops[i]-stops[i-1]));
  return colors[colors.length-1];
 }
}
class Paint {
 static final int ANTI_ALIAS_FLAG=1;
 Shader shader; ColorFilter filter;int color=Color.BLACK,alpha=255;
 Paint(int flags){}
 void setShader(Shader s){shader=s;} void setColor(int x){color=x;alpha=x>>>24;} void setAlpha(int a){alpha=a;}
 void setColorFilter(ColorFilter f){filter=f;}
}
class Path {
 enum FillType {EVEN_ODD} enum Direction {CW}
 void rewind(){} void setFillType(FillType t){}
 void addRect(float a,float b,float c,float d,Direction dir){}
 void addCircle(float a,float b,float r,Direction dir){}
 void addRoundRect(RectF r,float[] radii,Direction dir){}
}
class RectF {float top,bottom; RectF(float t,float b){top=t;bottom=b;}float height(){return bottom-top;}}
class Canvas {
 Paint lastPaint; Shader shader; ColorFilter filter;int color,alpha,depth;
 void capture(Paint p){lastPaint=p;shader=p.shader;filter=p.filter;color=p.color;alpha=p.alpha;}
 int sample(float y){int raw=((LinearGradient)shader).sample(y);return filter==null?raw:filter.apply(raw);}
 void drawRect(float a,float b,float c,float d,Paint p){capture(p);}
 void drawRect(RectF rect,Paint p){capture(p);}
 void drawPath(Path path,Paint p){capture(p);}
 void drawRoundRect(RectF r,float a,float b,Paint p){capture(p);}
 int save(){return ++depth;} void clipRect(float a,float b,float c,float d){} void restoreToCount(int x){depth=x-1;}
}
class ListView {
 int width=360,height=720;float y;
 int getWidth(){return width;} int getHeight(){return height;}float getY(){return y;}
}
class RecyclerListView {
 int plainCalls;
 public void drawBackgroundRect(Canvas canvas,RectF r,float top,float bottom,float alpha){plainCalls++;}
}
class Theme {static final int key_windowBackgroundGray=1;}
class CombinedCheck extends RecyclerListView {
 Paint profileV2BackgroundPaint=new Paint(1),profileV2CardPaint=new Paint(1);
 Path profileV2CardPath=new Path(); float[] profileV2CardRadii=new float[8];
 LinearGradient profileV2BackgroundGradient,profileV2HeaderGradient;
 int profileV2GradientWidth,profileV2GradientHeight,profileV2GradientOffset,profileV2GradientTop,profileV2GradientBottom;
 boolean profileV2GradientColorful;
 int[] profileV2CardColors=new int[25]; float[] profileV2CardStops=createProfileV2CardStops();
 private static final int PROFILE_V2_CARD_COLOR_CACHE_LIMIT=512;
 private final SparseIntArray profileV2CardColorCache=new SparseIntArray();
 private int profileV2CardColorEdge;
 private final ProfileV2CornerMask profileV2CornerMask=new ProfileV2CornerMask();
 float profileV2MusicNight;
 class TopView {boolean hasColorById=true;int color1=0xff124567,color2=0xff987654;}
 TopView topView=new TopView(); ListView listView=new ListView();
 int base=0xffcccccc; int getThemedColor(int k){return base;}
 boolean v2=true; boolean isProfileV2User(){return v2;}
 int getWidth(){return listView.width;}int getHeight(){return listView.height;}float getY(){return listView.y;}
 int dp(int x){return x;}
""" + methods + "\n" + corner + "\n" + card + r"""
 static void check(boolean x,String msg){if(!x)throw new AssertionError(msg);}
 void compare(Canvas c,boolean expectColor,float alpha) {
    drawProfileV2HeaderBackground(c);
    Shader header=c.shader;
    ColorFilter filter=c.filter;
    int[] headerSamples=new int[5];
    int[] ys={0,100,306,437,600};
    for(int i=0;i<ys.length;i++)headerSamples[i]=c.sample(ys[i]);
    int edge=getProfileV2RawBackgroundColorAtScreenY(600);
    int expected=getProfileV2BackgroundColorAtScreenY(600);
    check(headerSamples[4]==expected,"header shares dimmed card sample");
    drawProfileV2ListBackground(c);
    Shader list=c.shader;
    check(header!=list && c.alpha==255,"independent header/list material");
    check(c.filter==filter,"list/header identical dim filter instance");
    for(int i=0;i<ys.length;i++)check(c.sample(ys[i]-Math.round(listView.y))==headerSamples[i],"same screen Y, list/header pixel model");
    check(c.sample(600-Math.round(listView.y))==expected,"list edge agrees with card sample");
    for(int y:ys){
      int raw=getProfileV2RawBackgroundColorAtScreenY(y);
      check((filter==null?raw:filter.apply(raw))==getProfileV2BackgroundColorAtScreenY(y),"CPU sampling matches shader filter math");
    }
    check((expectColor&&profileV2MusicNight>.01f)==(filter!=null),"correct night filter presence");
    if(filter==null)check(expected==edge,"warm/ordinary/legacy raw sample preserved");
    for(int i=0;i<4;i++){
        boolean replaced=drawBitmapSectionCornerBackground(c,i,0,20,16,36);
        check(replaced==expectColor,"correct V2 colored corner gate");
        if(replaced){
            check(c.shader==list && c.filter==filter && c.alpha==255 && c.depth==0,"corner shares current list shader/filter and no stale card alpha");
            check(c.sample(600-Math.round(listView.y))==expected,"corner uses same filter as backdrop");
        }
    }
    int calls=plainCalls;
    drawBackgroundRect(c,new RectF(510,610),8,8,alpha);
    if(expectColor){
       check(c.lastPaint==profileV2CardPaint && c.filter==null && c.shader==null && c.alpha==Math.round(alpha*255),"solid card independent of corners");
       check(c.color==computeProfileV2CardColor(getProfileV2BackgroundColorAtScreenY(510+listView.y),topView.color1),"solid sample current");
       drawBackgroundRect(c,new RectF(70,250),8,16,alpha);
       check(c.lastPaint==profileV2CardPaint && c.filter==null && c.shader!=null && c.alpha==Math.round(alpha*255),"gradient re-entry");
       int[] colors=((LinearGradient)c.shader).colors;
       for(int i=0;i<25;i++)check(colors[i]==computeProfileV2CardColor(getProfileV2BackgroundColorAtScreenY(70+180*profileV2CardStops[i]+listView.y),topView.color1),"in-band current samples");
    }else check(plainCalls==calls+1,"uncolored card goes via unmodified base");
    drawProfileV2ListBackground(c);
    check(c.shader==list && c.filter==filter && c.alpha==255,"card alpha and shader don't bleed to list");
 }
 public static void main(String[] args){
    CombinedCheck t=new CombinedCheck(); Canvas c=new Canvas();
    t.topView.color1=0xff7a52c4;t.topView.color2=0xffca70c6;
    t.profileV2MusicNight=1f;t.drawProfileV2HeaderBackground(c);
    check(c.sample(600)==0xff3d2962,"full night synthetic #7A52C4 must darken to #3D2962");
    final Shader baseHeader=t.profileV2HeaderGradient,baseList=t.profileV2BackgroundGradient;
    int shaderAllocations=LinearGradient.allocations;
    for(int i=0;i<=256;i++){
       t.profileV2MusicNight=(i<=128?i:256-i)/128f;
       t.drawProfileV2ListBackground(c);
       check(c.shader==baseList&&t.profileV2HeaderGradient==baseHeader,"night alone must not rebuild base gradients");
       int raw=t.getProfileV2RawBackgroundColorAtScreenY(600);
       check((c.filter==null?raw:c.filter.apply(raw))==t.getProfileV2BackgroundColorAtScreenY(600),"all dim fractions share math");
    }
    check(LinearGradient.allocations==shaderAllocations,"no per-night-frame gradient allocations");
    check(LightingColorFilter.allocations==128,"fixed filter bank created once");
    t.profileV2MusicNight=1f;t.topView.hasColorById=false;t.compare(c,false,1f);
    t.topView.hasColorById=true;t.v2=false;t.compare(c,false,1f);
    t.v2=true;
    Random rand=new Random(743);
    for(int i=0;i<1200;i++){
        // Same edge and new centre, new edge, theme (uncolored), color restored, position and dimensions.
        if(i%3==0)t.topView.color2=rand.nextInt()|0xff000000;
        if(i%11==0)t.topView.color1=rand.nextInt()|0xff000000;
        if(i%7==0)t.base=rand.nextInt()|0xff000000;
        if(i%13==0)t.topView.hasColorById=!t.topView.hasColorById;
        t.listView.y=rand.nextFloat()*40-20;
        if(i%17==0)t.listView.height=640+i%200;
        t.profileV2MusicNight=Math.max(.02f,rand.nextFloat());
        t.compare(c,t.topView.hasColorById,rand.nextFloat());
        LinearGradient list=t.profileV2BackgroundGradient;
        check(list.top==-Math.round(t.listView.y) && list.bottom==437-Math.round(t.listView.y),"gradient offset");
        int expected=t.topView.hasColorById?t.topView.color1:t.base;
        check(list.colors[2]==expected,"theme cleared/updated endpoint");
    }
    check(LightingColorFilter.allocations==128,"no filter allocations during repeated warm/night/theme transitions");
    System.out.println("PASS: 257 forward/reverse night frames, 1,200 combined render sequences, 4,800 corner decisions, 2,400+ card/legacy draws; shared dim math, raw shader/paint isolation and fixed filter allocation.");
 }
}
""" + mask
with tempfile.TemporaryDirectory() as tmp:
    java=Path(tmp)/"CombinedCheck.java";java.write_text(harness)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",tmp,str(java),str(ui/"ProfileV2CardContrast.java"),str(ui/"ProfileV2CornerGeometry.java")],check=True)
    subprocess.run(["java","-cp",tmp,"org.telegram.ui.CombinedCheck"],check=True)
