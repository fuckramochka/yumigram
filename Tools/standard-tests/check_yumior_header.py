#!/usr/bin/env python3
"""Scoped solid header and all seven Yumior physical viewports; host and API signature tests, not Android rendering."""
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
# Only the explicit viewport routes may move the list's top margin or
# reset top padding. The shared install route remains geometry-neutral.
install=header[header.index("public static void install("):header.index("public static void applyHubTopViewport(")]
assert "setPadding(" not in install and "setViewLayoutMargins" not in header
assert "margins.topMargin = top;" in header
assert "list.setPadding(list.getPaddingLeft(), topContentPadding, list.getPaddingRight(), list.getPaddingBottom());" in header
assert "header.getBackground() instanceof SolidHeader" in header
assert "header.getOccupyStatusBar()" in header and "header.getExtraHeight()" in header
assert "header.setYumiorStableTopInset(Math.max(0, systemTop));" in header
# All native toolbar measurement, layout, and glass anchors consume the
# same row origin. A correction must not change only the list's geometry.
assert simple.count("getRowTop()") >= 6
assert "final int height = rowTop + rowHeight + extraHeight;" in simple
assert "final int buttonTop = rowTop + (rowHeight - dp(46)) / 2;" in simple
activity=(src/"org/telegram/ui/YumiSettingsActivity.java").read_text()
assert activity.count("YumiorHeaderContinuity.applyHubTopViewport(")==3
assert re.search(r"install\(simpleActionBar, listView, getResourceProvider\(\)\);\s*applyDockBottomInset\(mSystemInsets.bottom\);\s*YumiorHeaderContinuity.applyHubTopViewport\(simpleActionBar, listView, mSystemInsets.top\);",activity)
insets=activity[activity.index("public void onInsets("):activity.index("private void applyDockBottomInset(")]
assert insets.index("super.onInsets(")<insets.index("applyDockBottomInset(bottom)")<insets.index("YumiorHeaderContinuity.applyHubTopViewport(")
for name in ("YumiSettingsPage","YumiDiagnosticsActivity","YumiMusicFavoritesActivity"):
    detail=(src/f"org/telegram/ui/{name}.java").read_text()
    assert "applyHubTopViewport(" not in detail,name
    assert re.search(r"install\(simpleActionBar, listView, getResourceProvider\(\)\);\s+org.telegram.ui.Components.yumior.YumiorHeaderContinuity.applyDetailTopViewport\(simpleActionBar, listView, mSystemInsets.top\);",detail),name
    assert re.search(r"super.onInsets\(left, top, right, bottom\);\s+org.telegram.ui.Components.yumior.YumiorHeaderContinuity.applyDetailTopViewport\(simpleActionBar, listView, top\);",detail),name
    assert "tideDecoration.addTo" not in detail and "addTideSeam(" not in detail,name
for name in ("YumiInterfaceSettingsActivity","YumiPlayerSettingsActivity","YumiAiSettingsActivity","YumiUpdateActivity"):
    detail=(src/f"org/telegram/ui/{name}.java").read_text()
    assert "extends YumiSettingsPage" in detail,name
    assert "applyDetailTopViewport(" not in detail and "addTideSeam(" not in detail,name
    assert "boolean useSimpleActionBar()" in detail and "boolean isSupportEdgeToEdge()" in detail,name
    assert not re.search(r"void\s+onInsets\(",detail),name
decor=(pkg/"YumiorPageDecoration.java").read_text()
assert "SeamView" not in decor and "asCustomShadow" not in decor and "YumiorStyle.seam" not in decor
assert "applyTopViewport(header, list, systemTop, 0)" in header
assert "applyTopViewport(header, list, systemTop, AndroidUtilities.dp(8))" in header
assert "SCROLLBARS_INSIDE_OVERLAY" in header and "setVerticalScrollBarEnabled(true)" in header
assert "setScrollbarFadingEnabled(true)" in header and "YumiorStyle.isRtl(list)" in header
# The native navigation container consumes horizontal insets on VERTICAL
# pages, and fragment BaseFragment performs the stable system-only bottom
# pass before our scoped override (IME adjustment stays platform-owned).
nav=(src/"org/telegram/ui/ActionBar/ActionBarLayout.java").read_text()
assert "return isSupportEdgeToEdge() ?" in base and "EdgeToEdgeSupportMode.VERTICAL" in base
assert "final int consumedLeft = !isFullSupportEdgeToEdge" in nav
assert "final int consumedRight = !isFullSupportEdgeToEdge" in nav
assert "child.setPadding(paddingLeft, 0, paddingRight, paddingBottom)" in nav
assert "getDefaultWindowInsets(windowInsets, false)" in base
assert "BaseFragmentSimpleGlass.setListViewParams(" in base
assert 'android:windowSoftInputMode="adjustResize"' in (a.checkout.resolve()/"TMessagesProj/src/main/AndroidManifest.xml").read_text()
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
    # Extract the actual production inset setter and row-origin calculation
    # into the otherwise small fake bar. Do not duplicate the geometry logic.
    scoped_top=re.search(r"private int yumiorStableTopInset = -1;.*?private int getRowTop\(\) \{.*?\n    \}", simple, re.S).group(0)
    bar=put("org/telegram/ui/ActionBar/SimpleActionBar.java",'''package org.telegram.ui.ActionBar;
import android.graphics.drawable.Drawable;
import org.telegram.messenger.AndroidUtilities;
import org.telegram.ui.Components.blur3.drawable.color.BlurredBackgroundColorProvider;
public class SimpleActionBar {
 public Drawable background;public boolean search,action,back;public float s,a;public int extra=6,updates;public boolean occupiesStatus=true;public BlurredBackgroundColorProvider buttons;
 public Drawable getBackground(){return background;}
 public void setBackground(Drawable d){background=d;}
 public void setExtraHeight(int h){extra=h;}
 public int getExtraHeight(){return extra;}
 public boolean getOccupyStatusBar(){return occupiesStatus;}
 public int requests;
 public void requestLayout(){requests++;}
 private boolean occupyStatusBar=true;
 public int statusBarInset=-1;
 public int measureRowTop(){occupyStatusBar=occupiesStatus;return getRowTop();}
 public int measuredBottom(){return measureRowTop()+ActionBar.getCurrentActionBarHeight()+extra;}
 public void setButtonsGlassColorProvider(BlurredBackgroundColorProvider p){buttons=p;}
 public void updateButtonsGlassColors(){updates++;}
''' + scoped_top + '''
}''')
    fade=put("org/telegram/utils/glass/fade/GlassFadeBlurredDrawable.java",'''package org.telegram.utils.glass.fade;
import android.graphics.*;import android.graphics.drawable.Drawable;
public class GlassFadeBlurredDrawable extends Drawable {
 public void draw(Canvas c){} public void setAlpha(int a){} public void setColorFilter(ColorFilter f){} public int getOpacity(){return -3;}
}''')
    util=put("org/telegram/messenger/AndroidUtilities.java", "package org.telegram.messenger; public class AndroidUtilities {public static int statusBarHeight=24;public static int dp(float dp){return Math.round(dp);}}")
    action=put("org/telegram/ui/ActionBar/ActionBar.java", "package org.telegram.ui.ActionBar; public class ActionBar {public static int rowHeight=56; public static int getCurrentActionBarHeight(){return rowHeight;}}")
    # Isolate actual production RTL predicate from YumiorStyle (its unrelated
    # drawing dependencies are not required to test viewport behavior).
    style=(pkg/"YumiorStyle.java").read_text()
    rtl=re.search(r"public static boolean isRtl\(View view\)\s*\{[^}]+\}",style).group(0)
    loc=put("org/telegram/messenger/LocaleController.java", "package org.telegram.messenger; public class LocaleController {public static boolean isRTL;}")
    style_stub=put("org/telegram/ui/Components/yumior/YumiorStyle.java", "package org.telegram.ui.Components.yumior;import android.view.View;import org.telegram.messenger.LocaleController;public class YumiorStyle {"+rtl+"}")
    android=[
    put("android/view/View.java","""package android.view;public class View {
      public static final int LAYOUT_DIRECTION_RTL=1,SCROLLBARS_INSIDE_OVERLAY=0,SCROLLBAR_POSITION_LEFT=1,SCROLLBAR_POSITION_RIGHT=2;
      public int direction,scrollbarStyle=2,scrollbarEdge,scrollbarChanges;
      public boolean scrollEnabled,scrollFading;
      public int getLayoutDirection(){return direction;}
      public int getScrollBarStyle(){return scrollbarStyle;}public void setScrollBarStyle(int n){scrollbarStyle=n;scrollbarChanges++;}
      public boolean isVerticalScrollBarEnabled(){return scrollEnabled;}public void setVerticalScrollBarEnabled(boolean on){scrollEnabled=on;scrollbarChanges++;}
      public boolean isScrollbarFadingEnabled(){return scrollFading;}public void setScrollbarFadingEnabled(boolean on){scrollFading=on;scrollbarChanges++;}
      public int getVerticalScrollbarPosition(){return scrollbarEdge;}public void setVerticalScrollbarPosition(int n){scrollbarEdge=n;scrollbarChanges++;}
      }"""),
    put("android/view/ViewGroup.java","""package android.view;public class ViewGroup extends View {
      public static class LayoutParams {}
      public static class MarginLayoutParams extends LayoutParams {
       public int leftMargin=3,topMargin=-8,rightMargin=4,bottomMargin=-20;
      }
      public boolean clip;public int pL=5,pT=88,pR=7,pB=28,requests;
      public LayoutParams margins=new MarginLayoutParams();
      public LayoutParams getLayoutParams(){return margins;}
      public void requestLayout(){requests++;}
      public int getPaddingLeft(){return pL;}public int getPaddingTop(){return pT;}
      public int getPaddingRight(){return pR;}public int getPaddingBottom(){return pB;}
      public void setPadding(int l,int t,int r,int b){pL=l;pT=t;pR=r;pB=b;}
      public void setClipToPadding(boolean c){clip=c;}
      }"""),
    put("android/graphics/Canvas.java","package android.graphics;public class Canvas {}"),
    put("android/graphics/ColorFilter.java","package android.graphics;public class ColorFilter {}"),
    put("android/graphics/drawable/Drawable.java",'''package android.graphics.drawable; import android.graphics.*;
public abstract class Drawable { public abstract void draw(Canvas c);public abstract void setAlpha(int a);public abstract void setColorFilter(ColorFilter f);public abstract int getOpacity(); }'''),
    put("android/graphics/drawable/ColorDrawable.java",'''package android.graphics.drawable;import android.graphics.*;
public class ColorDrawable extends Drawable {private int color;public void setColor(int c){color=c;}public int getColor(){return color;}
 public void draw(Canvas c){}public void setAlpha(int a){}public void setColorFilter(ColorFilter f){}public int getOpacity(){return -1;} }''')]
    test=put("org/telegram/ui/Components/yumior/Test.java",'''package org.telegram.ui.Components.yumior;
import org.telegram.ui.ActionBar.*;import org.telegram.utils.glass.fade.*;import org.telegram.messenger.LocaleController;import org.telegram.messenger.AndroidUtilities;import android.graphics.drawable.*;import android.view.*;import java.util.*;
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
 // The same header can be reused with a new theme provider/context.
 P replacement=new P();replacement.primary=0xffffffff;replacement.secondary=0xffcccccc;
 YumiorHeaderContinuity.install(bar,list,replacement);ok(bar.background!=solid&&bar.buttons==bar.background);
 ColorDrawable replaced=(ColorDrawable)bar.background;ok(YumiorTokens.contrast(replacement.primary,replaced.getColor())>=4.5);
 YumiorHeaderContinuity.install(bar,list,replacement);ok(bar.background==replaced);
 // An already-native fade from an old retained settings view cannot survive the solid installation.
 SimpleActionBar old=new SimpleActionBar();old.setBackground(new GlassFadeBlurredDrawable());ViewGroup oldList=new ViewGroup();
 YumiorHeaderContinuity.install(old,oldList,p);ok(old.getBackground() instanceof ColorDrawable&&oldList.clip&&old.extra==0);
 // Unrelated/custom background is not overridden, nor is its clipping policy.
 SimpleActionBar other=new SimpleActionBar();ColorDrawable custom=new ColorDrawable();other.setBackground(custom);ViewGroup otherList=new ViewGroup();
 YumiorHeaderContinuity.install(other,otherList,p);ok(other.getBackground()==custom&&!otherList.clip&&other.extra==6);
 // Main hub now has physical margins and no native top overscan/padding
 // under its opaque toolbar, preserving every other reserve.
 ViewGroup.MarginLayoutParams margins=(ViewGroup.MarginLayoutParams) list.margins;
 YumiorHeaderContinuity.applyHubTopViewport(bar,list,24);
 ok(margins.topMargin==80&&list.pT==0&&list.pL==5&&list.pR==7&&list.pB==28);
 ok(margins.leftMargin==3&&margins.rightMargin==4&&margins.bottomMargin==-20&&list.clip);
 ok(list.scrollEnabled&&list.scrollFading&&list.scrollbarStyle==View.SCROLLBARS_INSIDE_OVERLAY&&list.scrollbarEdge==View.SCROLLBAR_POSITION_RIGHT);
 int requests=list.requests,changes=list.scrollbarChanges;
 YumiorHeaderContinuity.applyHubTopViewport(bar,list,24);ok(list.requests==requests&&list.scrollbarChanges==changes);
 // Details keep one small top reserve, independent of search state, instead
 // of a 44dp adapter item that was inserted/removed while entering search.
 ViewGroup detail=new ViewGroup();SimpleActionBar detailBar=new SimpleActionBar();
 YumiorHeaderContinuity.install(detailBar,detail,replacement);
 ViewGroup.MarginLayoutParams dm=(ViewGroup.MarginLayoutParams)detail.margins;
 YumiorHeaderContinuity.applyDetailTopViewport(detailBar,detail,24);
 ok(dm.topMargin==80&&detail.pT==8&&detail.pB==28&&detail.pL==5&&detail.pR==7);
 ok(detail.scrollEnabled&&detail.scrollFading&&detail.scrollbarEdge==View.SCROLLBAR_POSITION_RIGHT);
 requests=detail.requests;changes=detail.scrollbarChanges;
 YumiorHeaderContinuity.applyDetailTopViewport(detailBar,detail,24);
 ok(detail.requests==requests&&detail.scrollbarChanges==changes&&detail.pT==8);
 // On keyboard show/hide the native inset pass may restore margins/padding.
 // Top remains stable and bottom reserve stays exactly whatever native set.
 dm.topMargin=-24;detail.pT=104;detail.pB=116;dm.bottomMargin=-32;
 YumiorHeaderContinuity.applyDetailTopViewport(detailBar,detail,24);
 ok(dm.topMargin==80&&detail.pT==8&&detail.pB==116&&dm.bottomMargin==-32);
 dm.topMargin=-24;detail.pT=104;detail.pB=48;dm.bottomMargin=-24;
 LocaleController.isRTL=true;YumiorHeaderContinuity.applyDetailTopViewport(detailBar,detail,24);
 ok(dm.topMargin==80&&detail.pT==8&&detail.pB==48&&dm.bottomMargin==-24&&detail.scrollbarEdge==View.SCROLLBAR_POSITION_LEFT);
 LocaleController.isRTL=false;detail.direction=View.LAYOUT_DIRECTION_RTL;
 YumiorHeaderContinuity.applyDetailTopViewport(detailBar,detail,24);ok(detail.scrollbarEdge==View.SCROLLBAR_POSITION_LEFT);
 detail.direction=0;YumiorHeaderContinuity.applyDetailTopViewport(detailBar,detail,24);ok(detail.scrollbarEdge==View.SCROLLBAR_POSITION_RIGHT);
 // The native scrollbar and physical detail viewport must never leak to
 // unrelated custom-header settings.
 YumiorHeaderContinuity.applyDetailTopViewport(other,otherList,24);
 ok(otherList.pT==88&&!otherList.scrollEnabled&&!otherList.scrollFading);
 // BaseFragment re-installs glass overscan on inset callback; recompute once.
 margins.topMargin=-12;list.pT=96;list.pB=116;
 YumiorHeaderContinuity.applyHubTopViewport(bar,list,28);
 ok(margins.topMargin==84&&list.pT==0&&list.pB==116);
 ok(bar.measureRowTop()==28&&bar.measuredBottom()==margins.topMargin);
 // A modal/layer in portrait or landscape can have no occupied status bar.
 bar.occupiesStatus=false;ActionBar.rowHeight=48;
 YumiorHeaderContinuity.applyHubTopViewport(bar,list,0);ok(margins.topMargin==48&&list.pT==0);
 ok(bar.measureRowTop()==0&&bar.measuredBottom()==margins.topMargin);
 YumiorHeaderContinuity.applyHubTopViewport(bar,list,18);
 ok(bar.measureRowTop()==18&&bar.measuredBottom()==margins.topMargin&&margins.topMargin==66);
 YumiorHeaderContinuity.applyHubTopViewport(bar,list,0);
 ok(bar.measureRowTop()==0&&bar.measuredBottom()==margins.topMargin);
 // Tablet row, stable real inset larger than Android's statusBarHeight.
 bar.occupiesStatus=true;ActionBar.rowHeight=58;
 YumiorHeaderContinuity.applyHubTopViewport(bar,list,36);ok(margins.topMargin==94&&list.pT==0);
 ok(bar.measureRowTop()==36&&bar.measuredBottom()==margins.topMargin);
 // Resize/replay: when local cutout disappears the global status reserve
 // is used exactly once and repeated unchanged inset needs no relayout.
 YumiorHeaderContinuity.applyHubTopViewport(bar,list,4);
 ok(bar.measureRowTop()==24&&bar.measuredBottom()==margins.topMargin);
 int nativeRequests=bar.requests;
 YumiorHeaderContinuity.applyHubTopViewport(bar,list,4);ok(bar.requests==nativeRequests);
 // A retained scoped header whose background becomes custom must restore
 // native positioning; unscoped stock bars never adopt the local inset.
 bar.setBackground(custom);
 YumiorHeaderContinuity.applyHubTopViewport(bar,list,100);
 ok(bar.measureRowTop()==24&&bar.getBackground()==custom);
 bar.occupiesStatus=false;ok(bar.measureRowTop()==0);
 YumiorHeaderContinuity.install(other,otherList,p);
 ok(other.measureRowTop()==24&&other.requests==0);
 other.statusBarInset=12;ok(other.measureRowTop()==12);other.statusBarInset=-1;
 // Re-enable scoped geometry for additional checks below.
 bar.setBackground(null);YumiorHeaderContinuity.install(bar,list,p);
 bar.occupiesStatus=true;
 // Custom header and non-margin LP must be left alone.
 YumiorHeaderContinuity.applyHubTopViewport(other,otherList,24);
 ok(((ViewGroup.MarginLayoutParams)otherList.margins).topMargin==-8&&otherList.pT==88&&!otherList.clip);
 ViewGroup notMargin=new ViewGroup();notMargin.margins=new ViewGroup.LayoutParams();
 YumiorHeaderContinuity.applyHubTopViewport(bar,notMargin,24);ok(notMargin.pT==88&&!notMargin.clip);
 ok(YumiorHeaderContinuity.hubTopMargin(Integer.MAX_VALUE,Integer.MAX_VALUE,true,56,0)==Integer.MAX_VALUE);
 ok(YumiorHeaderContinuity.hubTopMargin(-1,-1,false,-1,-1)==0);
 // In normal geometry this is exactly the old native first-row origin
 // (negative margin + top reserve), not a second inset. Compare many
 // synthetic portrait/landscape/cutout/layer/density combinations.
 for(boolean occupy:new boolean[]{false,true})for(int row:new int[]{48,56,58})
 for(int i=0;i<=128;i++)for(int st:new int[]{0,16,24,32,52}){
   int safe=occupy?Math.max(i,st):i;
   int overscan=Math.max(8,48-safe);
   int oldOrigin=-overscan+safe+row+overscan;
   int fixed=YumiorHeaderContinuity.hubTopMargin(i,st,occupy,row,0);
   ok(fixed==oldOrigin&&fixed>=row+(occupy?st:0));
   // Actual scoped native method and actual viewport helper must agree.
   ActionBar.rowHeight=row;AndroidUtilities.statusBarHeight=st;
   bar.occupiesStatus=occupy;
   YumiorHeaderContinuity.applyHubTopViewport(bar,list,i);
   ok(bar.measureRowTop()==safe&&bar.measuredBottom()==fixed&&margins.topMargin==fixed);
   ok(other.measureRowTop()==st); // never-scoped native bar
 }
 Random rng=new Random(991);for(int i=0;i<2000;i++){
   int c=rng.nextInt()|0xff000000,nativeBg=rng.nextInt()|0xff000000,pr=rng.nextInt(),se=rng.nextInt(),st=rng.nextInt()|0xff000000;
   int result=YumiorHeaderContinuity.chooseHeader(c,nativeBg,st,pr,se);
   ok((result>>>24)==255);
   ok((YumiorTokens.luminance(result)>.7)==(YumiorTokens.luminance(st)>.7));
   if(YumiorHeaderContinuity.compatibleHeader(c,pr,se,st))ok(result==c);
   else if(YumiorHeaderContinuity.compatibleHeader(nativeBg,pr,se,st))ok(result==nativeBg);
   else ok(result==st);
 }
 System.out.println("PASS "+n+" header assertions: physical viewport, inset continuity, native state, theme & status, custom scope");
}}
''')
    common=[theme,provider,bar,fade,util,action,loc,style_stub,str(roles),str(pkg/"YumiorTokens.java"),str(pkg/"YumiorHeaderContinuity.java")]
    out=d/"out";out.mkdir()
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",str(out),*common,*android,test],check=True)
    subprocess.run(["java","-cp",str(out),"org.telegram.ui.Components.yumior.Test"],check=True)
    if a.android_jar:
        sdk=d/"sdk";sdk.mkdir()
        subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-cp",str(a.android_jar.resolve()),"-d",str(sdk),*common],check=True)
        print("PASS Android SDK signature compile of actual solid header helper (app dependencies stubbed).")
