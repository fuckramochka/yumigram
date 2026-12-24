#!/usr/bin/env python3
"""Exact card sample caching and solid-card rendering path.

Reference: Telegram-iOS 4334a025cfdfcbf10ed5d98d5f07914797e7c19f
ProfileScreen/Sources/ProfileCardColorCache.swift and ProfileCardResampleCache.swift.
"""
from pathlib import Path
import subprocess
import tempfile

root = Path(__file__).resolve().parents[2]
ui = root / "TMessagesProj/src/main/java/org/telegram/ui"
src = (ui / "ProfileActivity.java").read_text()
def extract(signature):
    start = src.index(signature)
    end = src.index("{", start) + 1
    depth = 1
    while depth:
        ch = src[end]
        depth += (ch == "{") - (ch == "}")
        end += 1
    return src[start:end]

methods = "\n".join(extract(sig) for sig in (
    "private int getProfileV2CardColor(",
    "private int computeProfileV2CardColor(",
    "private double linearRgb(",
    "private int cardChannel(",
    "private static boolean isProfileV2CardOutsideGradient(",
    "private int getProfileV2NightDimMultiplier(",
    "private static int applyProfileV2BackdropDim(",
    "private int getProfileV2BackgroundColorAtScreenY(",
    "private int getProfileV2RawBackgroundColorAtScreenY(",
    "private static float[] createProfileV2CardStops(",
))
# Exercise the actual section painter before its shape/rounding dispatch.
start = src.index("            final int edgeColor = topView.color1;", src.index("private class ClippedListView"))
end = src.index("            if (topRadius <= 0", start)
paint = src[start:end]
harness = """
package org.telegram.ui;
import java.util.*;
class CardCacheCheck {
    static class Color {
        static final int BLACK=0xff000000, WHITE=0xffffffff;
        static int red(int c){return c>>>16&255;}
        static int green(int c){return c>>>8&255;}
        static int blue(int c){return c&255;}
        static int rgb(int r,int g,int b){return 0xff000000 | r<<16 | g<<8 | b;}
    }
    static class ColorUtils {
        static int blendARGB(int a,int b,float t) {
            return Color.rgb((int)(Color.red(a)*(1-t)+Color.red(b)*t),
                             (int)(Color.green(a)*(1-t)+Color.green(b)*t),
                             (int)(Color.blue(a)*(1-t)+Color.blue(b)*t));
        }
    }
    static class SparseIntArray {
        TreeMap<Integer,Integer> map=new TreeMap<>();
        int current;
        int misses=0;
        int indexOfKey(int k){current=k; if(map.containsKey(k))return 0; misses++;return -1;}
        int valueAt(int i){return map.get(current);}
        void put(int k,int v){map.put(k,v);}
        int size(){return map.size();}
        void clear(){map.clear();}
    }
    static class Shader { enum TileMode { CLAMP } }
    static class LinearGradient extends Shader {
        int[] colors;
        static int count=0;
        LinearGradient(float a,float b,float c,float d,int[] colors,float[] stops,TileMode mode){
            this.colors=colors.clone(); count++;
        }
    }
    static class Paint {
        Shader shader;
        int color,alpha;
        void setShader(Shader x){shader=x;}
        void setColor(int x){color=x;alpha=x>>>24;}
        void setAlpha(int x){alpha=x;}
    }
    static class TopView { boolean hasColorById=true; int color1,color2; }
    static class Theme { static final int key_windowBackgroundGray=1; }
    static class Rect { float top,bottom; Rect(float a,float b){top=a;bottom=b;} float height(){return bottom-top;} }
    static class ListView { float y; float getY(){return y;} }
    TopView topView=new TopView();
    ListView listView=new ListView();
    float profileV2MusicNight;
    boolean isProfileV2User(){return true;}
    float density=1f;
    int getThemedColor(int k){return 0xff555555;}
    int dp(float x){return (int)Math.ceil(density*x);}
    float getY(){return 0;}
    final Paint profileV2CardPaint=new Paint();
    final int[] profileV2CardColors=new int[25];
    final float[] profileV2CardStops=createProfileV2CardStops();
    private static final int PROFILE_V2_CARD_COLOR_CACHE_LIMIT=512;
    private final SparseIntArray profileV2CardColorCache = new SparseIntArray();
    private int profileV2CardColorEdge;
""" + methods + """
    void paint(Rect rect,float alpha) {
""" + paint + """
    }
    static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    void compare(Rect rect,float alpha) {
        paint(rect,alpha);
        if (profileV2CardPaint.shader == null) {
            for (float fraction : profileV2CardStops) {
                int expected=computeProfileV2CardColor(getProfileV2BackgroundColorAtScreenY(rect.top+rect.height()*fraction+listView.getY()), topView.color1);
                check(profileV2CardPaint.color==expected, "flat path differs from original 25 sampled colors");
            }
        } else {
            int[] actual=((LinearGradient) profileV2CardPaint.shader).colors;
            for (int i=0;i<actual.length;i++) {
                int expected=computeProfileV2CardColor(getProfileV2BackgroundColorAtScreenY(rect.top+rect.height()*profileV2CardStops[i]+listView.getY()),topView.color1);
                check(actual[i]==expected, "stale gradient sample");
            }
        }
        check(profileV2CardPaint.alpha==Math.round(alpha*255),"per-card alpha reset");
    }
    public static void main(String[] args) {
        CardCacheCheck c=new CardCacheCheck();
        c.topView.color1=0xff334499; c.topView.color2=0xffaa3344;
        c.compare(new Rect(500,620),.5f);
        int misses=c.profileV2CardColorCache.misses;
        for(int i=0;i<500;i++)c.compare(new Rect(500+i,620+i),.9f);
        check(misses==1 && c.profileV2CardColorCache.misses==1 && LinearGradient.count==0,
              "flat scrolling cards should reuse sample and never allocate gradient");
        c.compare(new Rect(150,350),.8f);
        check(c.profileV2CardPaint.shader!=null,"re-enter gradient");
        c.compare(new Rect(-160,-10),1f);
        check(c.profileV2CardPaint.shader==null,"leaving gradient clears shader");
        Random r=new Random(32);
        for(int i=0;i<4000;i++) {
            if(i%13==0)c.topView.color1=r.nextInt()|0xff000000;
            if(i%7==0)c.topView.color2=r.nextInt()|0xff000000;
            if(i%11==0)c.profileV2MusicNight=r.nextFloat();
            c.density=new float[]{1,1.25f,2.625f,3}[i%4];
            c.listView.y=r.nextFloat()*120-60;
            float start=r.nextFloat()*2000-500;
            c.compare(new Rect(start,start+r.nextFloat()*220+1), r.nextFloat());
            int sample=r.nextInt()|0xff000000;
            check(c.getProfileV2CardColor(sample,c.topView.color1)==c.computeProfileV2CardColor(sample,c.topView.color1),"actual edge and color cache key");
            check(c.profileV2CardColorCache.size()<=512,"bounded cache");
        }
        // Force an overflowing sequence under the same edge.
        for(int i=0;i<600;i++) check(c.getProfileV2CardColor(i|0xff000000,c.topView.color1)==c.computeProfileV2CardColor(i|0xff000000,c.topView.color1),"capacity turnover");
        check(c.profileV2CardColorCache.size()<=512,"bounded after eviction");
        System.out.println("PASS: 4503 card draws x 25 exact original color samples, peer/center/night/offset/density changes, capacity, flat-to-gradient-to-flat and alpha; 501 uniform draws with one calculation and no gradient allocations");
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    java = Path(tmp) / "CardCacheCheck.java"
    java.write_text(harness)
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", tmp, str(java), str(ui/"ProfileV2CardContrast.java")], check=True)
    subprocess.run(["java", "-cp", tmp, "org.telegram.ui.CardCacheCheck"], check=True)
