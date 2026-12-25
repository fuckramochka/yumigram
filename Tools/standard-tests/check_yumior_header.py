#!/usr/bin/env python3
"""Source and host fixture: preserve the original registered fade/callback and native search state.
Android SDK signature compile is optional; the host fixture is not device or glass rendering.
"""
import argparse
from pathlib import Path
import subprocess
import tempfile

parser=argparse.ArgumentParser()
parser.add_argument("checkout",type=Path)
parser.add_argument("--android-jar",type=Path)
a=parser.parse_args()
src=a.checkout.resolve()/"TMessagesProj/src/main/java"
pkg=src/"org/telegram/ui/Components/yumior"
theme_real=(src/"org/telegram/ui/ActionBar/Theme.java").read_text()
roles=src/"org/telegram/messenger/yumigram/style/ThemeRoles.java"
simple=(src/"org/telegram/ui/ActionBar/SimpleActionBar.java").read_text()
base=(src/"org/telegram/ui/ActionBar/BaseFragment.java").read_text()
glass=(src/"org/telegram/utils/glass/BaseFragmentSimpleGlass.java").read_text()
engine=(src/"org/telegram/utils/glass/GlassEngine.java").read_text()
assert "header.setBackground(simpleGlass.createActionBarFadeDrawable(header));" in base
assert base.index("header.setBackground(simpleGlass.createActionBarFadeDrawable(header));")<base.index("onViewCreated(view);")
assert "glassEngine.registerDrawable(view, glassBlurredFadeDrawable);" in glass
assert "state.drawable.updateColors();" in engine and "state.view.invalidate();" in engine
for m in ("isSearchFieldVisible()", "getSearchFactor()", "isActionModeShowed()", "getActionModeFactor()", "hasBackAction()"):
    assert m in simple
controls=(pkg/"YumiorControls.java").read_text()
assert "key == Theme.key_settings_listSelector" in controls
with tempfile.TemporaryDirectory() as d:
    d=Path(d)
    def put(p,s):
        f=d/p;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(s);return str(f)
    theme=put("org/telegram/ui/ActionBar/Theme.java",'''package org.telegram.ui.ActionBar; public class Theme {
public interface ResourcesProvider { int getColor(int key); default int getColorOrDefault(int key){return getColor(key);} }
public interface Colorable { void updateColors(); }
public static int getColor(int key,ResourcesProvider p){return p==null?0xff000000:p.getColor(key);}
public static int getNonAnimatedColor(int k){return 0xff000000;}
public static final int key_windowBackgroundWhite=1,key_dialogBackground=2,key_windowBackgroundWhiteInputField=3,key_windowBackgroundWhiteBlackText=4,key_windowBackgroundWhiteGrayText=5,key_windowBackgroundWhiteBlueText=6,key_windowBackgroundWhiteGrayText4=7,key_chat_inBubbleSelected=8,key_text_RedRegular=9,key_dialogBackgroundGray=10,key_chat_messagePanelBackground=11,key_chat_inBubble=12,key_chat_outBubble=13,key_windowBackgroundGray=14;
}''')
    # Separate Android SDK compile uses these app stubs against the real android.jar.
    bar=put("org/telegram/ui/ActionBar/SimpleActionBar.java",'''package org.telegram.ui.ActionBar;
import android.graphics.drawable.Drawable;
public class SimpleActionBar {
 public Drawable background;public boolean search,action,back;public float s,a;
 public Drawable getBackground(){return background;}
 public void setBackground(Drawable d){if(background!=null)background.setCallback(null);background=d;}
 public boolean isSearchFieldVisible(){return search;} public float getSearchFactor(){return s;}
 public boolean isActionModeShowed(){return action;} public float getActionModeFactor(){return a;}
 public boolean hasBackAction(){return back;}
}''')
    fade=put("org/telegram/utils/glass/fade/GlassFadeBlurredDrawable.java",'''package org.telegram.utils.glass.fade;
import android.graphics.*;import android.graphics.drawable.Drawable;
public class GlassFadeBlurredDrawable extends Drawable {
 public int draws; public void draw(Canvas c){draws++;}
 public void setAlpha(int a){} public void setColorFilter(ColorFilter f){} public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}''')
    android=[
    put("android/graphics/Rect.java","package android.graphics;public class Rect {}"),
    put("android/graphics/ColorFilter.java","package android.graphics;public class ColorFilter {}"),
    put("android/graphics/PixelFormat.java","package android.graphics;public class PixelFormat {public static final int TRANSLUCENT=-3;}"),
    put("android/graphics/Canvas.java","package android.graphics;public class Canvas {public int solids;public void drawRect(Rect r, Paint p){solids++;}}"),
    put("android/graphics/Paint.java","package android.graphics;public class Paint {public void setColor(int c){} public void setAlpha(int a){} public void setColorFilter(ColorFilter f){} }"),
    put("android/graphics/drawable/Drawable.java",'''package android.graphics.drawable; import android.graphics.*;
public abstract class Drawable { public interface Callback {} private Callback callback;
public void setCallback(Callback c){callback=c;} public Callback getCallback(){return callback;}
public Rect getBounds(){return new Rect();}public void invalidateSelf(){}
public abstract void draw(Canvas c);public abstract void setAlpha(int a);public abstract void setColorFilter(ColorFilter f);public abstract int getOpacity(); }'''),
    put("android/graphics/drawable/LayerDrawable.java",'''package android.graphics.drawable;import android.graphics.*;
public class LayerDrawable extends Drawable implements Drawable.Callback {
 public static final int PADDING_MODE_STACK=1;public final Drawable[] layers;
 public LayerDrawable(Drawable[] d){layers=d;for(Drawable x:d)x.setCallback(this);}
 public void setPaddingMode(int m){} public void draw(Canvas c){for(Drawable x:layers)x.draw(c);}
 public void setAlpha(int a){for(Drawable x:layers)x.setAlpha(a);}public void setColorFilter(ColorFilter f){}
 public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}''')]
    test=put("org/telegram/ui/Components/yumior/Test.java",'''package org.telegram.ui.Components.yumior;
import org.telegram.ui.ActionBar.*;import org.telegram.utils.glass.fade.*;import android.graphics.*;import android.graphics.drawable.*;import java.util.*;
public class Test {
static int n;static void ok(boolean b){n++;if(!b)throw new AssertionError();}
static class P implements Theme.ResourcesProvider {
 int primary=0xffffffff, secondary=0xffb0b0b0, bg=0xff131313;
 public int getColor(int k){if(k==Theme.key_windowBackgroundWhiteBlackText)return primary;if(k==Theme.key_windowBackgroundWhiteGrayText)return secondary;if(k==Theme.key_windowBackgroundWhiteBlueText)return 0xffefa2ca;return bg;}
}
static void draw(SimpleActionBar bar, GlassFadeBlurredDrawable fade, boolean expected) {
 Canvas c=new Canvas();int before=fade.draws;bar.getBackground().draw(c);
 ok(c.solids==(expected?1:0));ok(fade.draws==before+1); // original still draws; overlay is exact no-op in fallback
}
public static void main(String[] args) {
 P p=new P();SimpleActionBar bar=new SimpleActionBar();GlassFadeBlurredDrawable f=new GlassFadeBlurredDrawable();bar.setBackground(f);
 YumiorHeaderContinuity.install(bar,p);
 ok(bar.getBackground()!=f&&f.getCallback()==bar.getBackground());
 Drawable wrapper=bar.getBackground();YumiorHeaderContinuity.install(bar,p);ok(wrapper==bar.getBackground());
 draw(bar,f,true);
 bar.search=true;draw(bar,f,false);bar.search=false;bar.s=.6f;draw(bar,f,false);bar.s=0;
 bar.action=true;draw(bar,f,false);bar.action=false;bar.a=.5f;draw(bar,f,false);bar.a=0;
 bar.back=true;draw(bar,f,false);bar.back=false;draw(bar,f,true);
 wrapper.setAlpha(120);draw(bar,f,false);wrapper.setAlpha(255);draw(bar,f,true);
 p.secondary=0xff000000;((Theme.Colorable)wrapper).updateColors();draw(bar,f,false);
 p.secondary=0xffb0b0b0;((Theme.Colorable)wrapper).updateColors();draw(bar,f,true);
 SimpleActionBar other=new SimpleActionBar();YumiorHeaderContinuity.install(other,p);ok(other.getBackground()==null);
 Random rng=new Random(991);for(int i=0;i<2000;i++){
 int h=rng.nextInt()|0xff000000,pr=rng.nextInt(),se=rng.nextInt(),st=rng.nextInt()|0xff000000;
 boolean safe=YumiorHeaderContinuity.compatibleHero(h,pr,se,st);
 if(safe){ok(YumiorTokens.contrast(YumiorTokens.over(pr,h),h)>=4.5);ok(YumiorTokens.contrast(YumiorTokens.over(se,h),h)>=4.5);ok((YumiorTokens.luminance(h)>.7)==(YumiorTokens.luminance(st)>.7));}
 for(int flags=0;flags<32;flags++)ok(YumiorHeaderContinuity.shouldShowHero(safe,(flags&1)!=0,(flags&2)!=0?.5f:0,(flags&4)!=0,(flags&8)!=0?.5f:0,(flags&16)!=0)==(safe&&flags==0));
 }
 System.out.println("PASS "+n+" header assertions: native fade identity/callback, search/action/menu fallback, contrast/status icon policy");
}}
''')
    common=[theme,bar,fade,str(roles),str(pkg/"YumiorTokens.java"),str(pkg/"YumiorHeaderContinuity.java")]
    out=d/"out";out.mkdir()
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",str(out),*common,*android,test],check=True)
    subprocess.run(["java","-cp",str(out),"org.telegram.ui.Components.yumior.Test"],check=True)
    if a.android_jar:
        sdk=d/"sdk";sdk.mkdir()
        subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-cp",str(a.android_jar.resolve()),"-d",str(sdk),*common],check=True)
        print("PASS Android SDK signature compile of actual header helper (app dependencies stubbed).")
