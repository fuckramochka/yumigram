#!/usr/bin/env python3
"""Actual music progress draw block and palette, synthetic native color model."""
from pathlib import Path
import re,sys,tempfile,subprocess
root=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parents[2]
ui=root/"TMessagesProj/src/main/java/org/telegram/ui"
music=(ui/"Components/ProfileMusicView.java").read_text()
profile=(ui/"ProfileActivity.java").read_text()
theme=(ui/"ActionBar/Theme.java").read_text()
theme_colors=(ui/"ActionBar/ThemeColors.java").read_text()
assert "btnColor = Color.WHITE;" in profile and "computePerceivedBrightness(getThemedColor(Theme.key_actionBarDefault)) > .8f" in profile
assert "defaultColors[key_featuredStickers_addButton] = TELEGRAM_COLOR;" in theme_colors
native_accent=re.search(r"TELEGRAM_COLOR\s*=\s*(0x[0-9a-fA-F]+)",theme_colors).group(1)
assert "public static int getColor(int key, ResourcesProvider provider)" in theme
assert "return provider.getColor(key);" in theme
# Theme-only accent changes may leave the white material unchanged; the real
# theme delegate still invokes updatedPeerColor() -> musicView.setColor(peerColor)
# -> invalidate(), so existing paused progress gets repainted.
assert "updatedPeerColor();" in profile.split("private void themeDelegateThemeColors()",1)[1]
assert "musicView.setColor(peerColor);" in profile.split("private void updatedPeerColor()",1)[1]
assert "invalidate();" in music.split("public void setColor(MessagesController.PeerColor peerColor)",1)[1].split("public void setButtonColor",1)[0]
def body(s,a):
 b=s.index("{",a)+1;d=1
 while d:
  d+=(s[b]=="{")-(s[b]=="}"); b+=1
 return s[a:b]
a=music.index("        if (profileV2) {\n            final float fraction = getProfilePlaybackProgress();")
draw=body(music,a)
palette=body(music,music.index("private int getProfileV2ProgressFill(")) if "private int getProfileV2ProgressFill(" in music else ""
assert "if (alpha <= 0)" in music.split("protected void onDraw(",1)[1].split(draw,1)[0]
harness=r"""
class Color {
    static float[] lastHsv;
    static int alpha(int c){return c>>>24;}
    static void colorToHSV(int color,float[] hsv){
        java.awt.Color.RGBtoHSB((color>>>16)&255,(color>>>8)&255,color&255,hsv);
        lastHsv=hsv;
    }
    static int HSVToColor(int alpha,float[] hsv){
        return (alpha<<24)|(java.awt.Color.HSBtoRGB(hsv[0],hsv[1],hsv[2])&0xffffff);
    }
}
class ColorUtils{
    static int setAlphaComponent(int c,int a){if(a<0||a>255)throw new IllegalArgumentException();return (c&0xffffff)|(a<<24);}
}
class Theme{
    static final int key_featuredStickers_addButton=7;
    static boolean dark;
    static Object expectedProvider;
    static int accent=NATIVE_ACCENT,reads;
    static boolean isCurrentThemeDark(){return dark;}
    static int getColor(int key,Object provider){
        if(key!=key_featuredStickers_addButton || provider!=expectedProvider)throw new AssertionError("wrong provider/key");
        reads++;return accent;
    }
}
class Paint{
    int color;
    void setColor(int c){color=c;}
}
class Rect{
    float left=10,top=20,bottom=44;
    float width(){return 200;}
}
class Canvas{
    int count,clips,sample;float right;
    void save(){}void restore(){}
    void clipPath(Object p){clips++;}
    void drawRect(float left,float top,float right,float bottom,Paint paint){
        count++;sample=paint.color;this.right=right;
    }
}
class ProgressPaletteCheck{
    static int checks;
    boolean profileV2=true,hasColorById,profileV2MusicPlaying=true,attached=true;
    int buttonColor=0xffffffff;
    final Object resourcesProvider=new Object();
    final float[] profileV2ProgressHsv=new float[3];
    final Paint progressPaint=new Paint();
    final Rect rect=new Rect(); Object clipPath=new Object();
    float scrubFraction=-1,progress=.5f;
    int invalidations;
    ProgressPaletteCheck(){Theme.expectedProvider=resourcesProvider;}
    float getProfilePlaybackProgress(){return progress;}
    boolean isAttachedToWindow(){return attached;}
    void postInvalidateDelayed(int delay){invalidations++;}
    PALETTE
    Canvas draw(float alpha){
        Canvas canvas=new Canvas();DRAW
        return canvas;
    }
    static void check(boolean b,String label){checks++;if(!b)throw new AssertionError(label);}
    static void eq(int a,int b,String why){check(a==b,why+" got "+Integer.toHexString(a)+" expected "+Integer.toHexString(b));}
    static int compositeOpaque(int top,int base){
        int a=top>>>24,out=0xff000000;
        for(int shift:new int[]{16,8,0}){
            int s=(top>>>shift)&255,d=(base>>>shift)&255;
            out|=Math.round((s*a+d*(255-a))/255f)<<shift;
        }
        return out;
    }
    public static void main(String[] args){
        ProgressPaletteCheck q=new ProgressPaletteCheck();
        Theme.dark=false;Canvas light=q.draw(1);
        check(light.count==1&&light.clips==1&&light.right==110,"native clipped half progress");
        eq(light.sample,(0x38000000|Theme.accent&0xffffff),"plain light theme accent, not white material");
        check(compositeOpaque(light.sample,0xffffffff)!=0xffffffff,"light no-glass fill visible on white");
        eq(compositeOpaque(light.sample,0xffffffff),0xffcee9fc,"default blue on white exact composite");
        check(q.invalidations==1,"progress scheduling preserved");
        Theme.accent=0xff3467a2;q.profileV2MusicPlaying=false;
        Canvas paused=q.draw(1);
        eq(paused.sample,0x383467a2,"paused changed provider accent no material change");
        check(q.invalidations==1,"paused does not schedule");
        Theme.dark=true;q.buttonColor=0xff232323;
        eq(q.draw(1).sample,0x663467a2,"plain dark accent not white HSV");
        eq(q.draw(.25f).sample,0x1a3467a2,"dark fade opacity");
        Theme.dark=false;eq(q.draw(.25f).sample,0x0e3467a2,"light fade opacity");
        Theme.accent=0x40345678;eq(q.draw(1).sample,0x38345678,"exact fixed alpha, provider RGB retained");
        q.hasColorById=true;q.buttonColor=0x705890c2;Theme.dark=false;
        int coloredLight=q.draw(1).sample;
        check(Color.alpha(coloredLight)==102,"colored light native 0.4 opacity");
        Theme.dark=true;eq(q.draw(1).sample,coloredLight,"colored dark same hue and opacity");
        check((coloredLight&0xffffff)!=0xffffff,"colored RGB not forced white");
        float[] prepared=Color.lastHsv;
        for(int i=0;i<500;i++){q.progress=i/500f;q.draw(.5f);}
        check(Color.lastHsv==prepared,"no per-progress HSV allocation");
        q.buttonColor=0x70c25983;
        int peer=q.draw(1).sample;check(peer!=coloredLight,"live peer tint refreshed");
        q.buttonColor=0;int fallback=q.draw(1).sample;
        check((fallback>>>24)==102,"valid colored fallback provider hue");
        q.hasColorById=false;Theme.dark=false;q.buttonColor=0xffffffff;
        eq(q.draw(1).sample,0x38345678,"clear peer restores exact provider accent");
        int reads=Theme.reads;q.progress=0;check(q.draw(1).count==0&&Theme.reads==reads,"zero progress no lookup/draw");
        q.profileV2=false;q.progress=.5f;
        check(q.draw(1).count==0&&Theme.reads==reads,"legacy disabled fill unchanged");
        System.out.println("PASS: "+checks+" actual V2 progress palette/draw checks, 500 repeated frames, no media");
    }
}
""".replace("NATIVE_ACCENT",native_accent).replace("PALETTE",palette).replace("DRAW",draw)
with tempfile.TemporaryDirectory() as t:
 f=Path(t)/"ProgressPaletteCheck.java";f.write_text(harness)
 subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",t,str(f)],check=True)
 subprocess.run(["java","-cp",t,"ProgressPaletteCheck"],check=True)
