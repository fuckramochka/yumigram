#!/usr/bin/env python3
"""T5 scoped solid header + clip/inset contract; host and API signature tests, not Android rendering."""
import argparse
import re
from pathlib import Path
import subprocess
import tempfile

parser=argparse.ArgumentParser()
parser.add_argument("checkout",type=Path)
parser.add_argument("--android-jar",type=Path)
a=parser.parse_args()
src=a.checkout.resolve()/"TMessagesProj/src/main/java"
pkg=src/"org/telegram/ui/Components/yumior"
roles=src/"org/telegram/messenger/yumigram/style/ThemeRoles.java"
simple=(src/"org/telegram/ui/ActionBar/SimpleActionBar.java").read_text()
base=(src/"org/telegram/ui/ActionBar/BaseFragment.java").read_text()
glass=(src/"org/telegram/utils/glass/BaseFragmentSimpleGlass.java").read_text()
# Non-Yumior simple screens retain native glass, padding and inset computation.
assert "if (useFadeDrawableForActionBar() && header != null)" in base
assert "header.setBackground(simpleGlass.createActionBarFadeDrawable(header));" in base
assert base.index("header.setBackground(simpleGlass.createActionBarFadeDrawable(header));")<base.index("onViewCreated(view);")
assert "BaseFragmentSimpleGlass.setListViewParams(listViewForSimpleGlass, getSimpleGlassTopInset(), mSystemInsets.bottom" in base
assert "glassEngine.registerDrawable(view, glassBlurredFadeDrawable);" in glass
assert "listView.setClipToPadding(false);" in glass and "simpleActionBar.setExtraHeight(dp(6));" in glass
assert "public void setButtonsGlassColorProvider(" in simple and "public void updateButtonsGlassColors()" in simple
assert "public void setExtraHeight(int value)" in simple
for name in ("YumiSettingsActivity","YumiSettingsPage","YumiDiagnosticsActivity","YumiMusicFavoritesActivity"):
    s=(src/f"org/telegram/ui/{name}.java").read_text()
    assert re.search(r'protected\s+boolean\s+useFadeDrawableForActionBar\(\)\s*\{\s*return\s+false\s*;\s*\}', s), name
    assert "YumiorHeaderContinuity.install(simpleActionBar, listView, getResourceProvider());" in s,name
    assert s.index("super.onViewCreated(view);")<s.index("YumiorHeaderContinuity.install(simpleActionBar, listView"),name
    if name=="YumiSettingsActivity":
        assert 'simpleActionBar.setTitle("");' not in s,"Hub must not clear native localized title"
header=(pkg/"YumiorHeaderContinuity.java").read_text()
assert "list.setClipToPadding(true);" in header
assert "header.setExtraHeight(0);" in header
assert "header.setButtonsGlassColorProvider(solid);" in header
assert "setPadding(" not in header and "setViewLayoutMargins" not in header
assert not any(x in header for x in ("setTitle(", "setActionBarMenuOnItemClick(", "setBackButtonDrawable(", "setBackButtonImage("))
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
    provider=put("org/telegram/ui/Components/blur3/drawable/color/BlurredBackgroundColorProvider.java",'''package org.telegram.ui.Components.blur3.drawable.color;
public interface BlurredBackgroundColorProvider {int getShadowColor();int getBackgroundColor();int getStrokeColorTop();int getStrokeColorBottom();}''')
    bar=put("org/telegram/ui/ActionBar/SimpleActionBar.java",'''package org.telegram.ui.ActionBar;
import android.graphics.drawable.Drawable;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;
public class SimpleActionBar {
 public Drawable background;public boolean search,action,back;public float s,a;public int extra=6,updates;public BlurredBackgroundColorProvider buttons;
 public Drawable getBackground(){return background;}
 public void setBackground(Drawable d){background=d;}
 public void setExtraHeight(int h){extra=h;}
 public void setButtonsGlassColorProvider(BlurredBackgroundColorProvider p){buttons=p;}
 public void updateButtonsGlassColors(){updates++;}
}''')
    fade=put("org/telegram/utils/glass/fade/GlassFadeBlurredDrawable.java",'''package org.telegram.utils.glass.fade;
import android.graphics.*;import android.graphics.drawable.Drawable;
public class GlassFadeBlurredDrawable extends Drawable {
 public void draw(Canvas c){} public void setAlpha(int a){} public void setColorFilter(ColorFilter f){} public int getOpacity(){return -3;}
}''')
    android=[
    put("android/view/ViewGroup.java","package android.view;public class ViewGroup {public boolean clip;public final int pT=88,pB=28;public void setClipToPadding(boolean c){clip=c;} }"),
    put("android/graphics/Canvas.java","package android.graphics;public class Canvas {}"),
    put("android/graphics/ColorFilter.java","package android.graphics;public class ColorFilter {}"),
    put("android/graphics/drawable/Drawable.java",'''package android.graphics.drawable; import android.graphics.*;
public abstract class Drawable { public abstract void draw(Canvas c);public abstract void setAlpha(int a);public abstract void setColorFilter(ColorFilter f);public abstract int getOpacity(); }'''),
    put("android/graphics/drawable/ColorDrawable.java",'''package android.graphics.drawable;import android.graphics.*;
public class ColorDrawable extends Drawable {private int color;public void setColor(int c){color=c;}public int getColor(){return color;}
 public void draw(Canvas c){}public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}public int getOpacity(){return -1;} }''')]
    test=put("org/telegram/ui/Components/yumior/Test.java",'''package org.telegram.ui.Components.yumior;
import org.telegram.ui.ActionBar.*;import org.telegram.utils.glass.fade.*;import android.graphics.drawable.*;import android.view.*;import java.util.*;
public class Test {
static int n;static void ok(boolean b){n++;if(!b)throw new AssertionError();}
static class P implements Theme.ResourcesProvider {
 int primary=0xffffffff, secondary=0xffb0b0b0, bg=0xff131313,status=0xff131313;
 public int getColor(int k){if(k==Theme.key_windowBackgroundWhiteBlackText)return primary;if(k==Theme.key_windowBackgroundWhiteGrayText)return secondary;if(k==Theme.key_windowBackgroundWhiteBlueText)return 0xffefa2ca;if(k==Theme.key_windowBackgroundGray)return status;return bg;}
}
public static void main(String[] args) {
 P p=new P();SimpleActionBar bar=new SimpleActionBar();ViewGroup list=new ViewGroup();
 bar.search=true;bar.action=true;bar.back=true;bar.s=.6f;bar.a=.4f;
 YumiorHeaderContinuity.install(bar,list,p);
 ok(list.clip&&list.pT==88&&list.pB==28&&bar.extra==0);
 ok(bar.getBackground() instanceof ColorDrawable&&bar.getBackground() instanceof Theme.Colorable);
 ok(bar.buttons==bar.getBackground()&&bar.buttons.getShadowColor()==0&&bar.buttons.getStrokeColorTop()==0&&bar.buttons.getStrokeColorBottom()==0);
 ok(bar.search&&bar.action&&bar.back&&bar.s==.6f&&bar.a==.4f); // native state untouched
 ColorDrawable solid=(ColorDrawable)bar.getBackground();
 ok((solid.getColor()>>>24)==255);
 ok(YumiorTokens.contrast(p.primary,solid.getColor())>=4.5);
 ok(YumiorTokens.contrast(p.secondary,solid.getColor())>=4.5);
 ok(YumiorTokens.contrast(p.primary,bar.buttons.getBackgroundColor())>=4.5);
 YumiorHeaderContinuity.install(bar,list,p);ok(solid==bar.getBackground()&&bar.updates>0);
 p.primary=0xff171717;p.secondary=0xff595959;p.bg=0xfff7f7f7;p.status=p.bg;
 ((Theme.Colorable)solid).updateColors();
 ok(YumiorTokens.luminance(solid.getColor())>.7&&YumiorTokens.contrast(p.primary,solid.getColor())>=4.5);
 ok(YumiorTokens.contrast(p.secondary,solid.getColor())>=4.5);
 // An already-native fade from an old retained settings view cannot survive the solid installation.
 SimpleActionBar old=new SimpleActionBar();old.setBackground(new GlassFadeBlurredDrawable());ViewGroup oldList=new ViewGroup();
 YumiorHeaderContinuity.install(old,oldList,p);ok(old.getBackground() instanceof ColorDrawable&&oldList.clip&&old.extra==0);
 // Unrelated/custom background is not overridden, nor is its clipping policy.
 SimpleActionBar other=new SimpleActionBar();ColorDrawable custom=new ColorDrawable();other.setBackground(custom);ViewGroup otherList=new ViewGroup();
 YumiorHeaderContinuity.install(other,otherList,p);ok(other.getBackground()==custom&&!otherList.clip&&other.extra==6);
 Random rng=new Random(991);for(int i=0;i<2000;i++){
   int c=rng.nextInt()|0xff000000,nativeBg=rng.nextInt()|0xff000000,pr=rng.nextInt(),se=rng.nextInt(),st=rng.nextInt()|0xff000000;
   int result=YumiorHeaderContinuity.chooseHeader(c,nativeBg,st,pr,se);
   ok((result>>>24)==255);
   ok((YumiorTokens.luminance(result)>.7)==(YumiorTokens.luminance(st)>.7));
   if(YumiorHeaderContinuity.compatibleHeader(c,pr,se,st))ok(result==c);
   else if(YumiorHeaderContinuity.compatibleHeader(nativeBg,pr,se,st))ok(result==nativeBg);
   else ok(result==st);
 }
 System.out.println("PASS "+n+" header assertions: opaque/clip/height, native state, theme & status, custom scope");
}}
''')
    common=[theme,provider,bar,fade,str(roles),str(pkg/"YumiorTokens.java"),str(pkg/"YumiorHeaderContinuity.java")]
    out=d/"out";out.mkdir()
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",str(out),*common,*android,test],check=True)
    subprocess.run(["java","-cp",str(out),"org.telegram.ui.Components.yumior.Test"],check=True)
    if a.android_jar:
        sdk=d/"sdk";sdk.mkdir()
        subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-cp",str(a.android_jar.resolve()),"-d",str(sdk),*common],check=True)
        print("PASS Android SDK signature compile of actual solid header helper (app dependencies stubbed).")
