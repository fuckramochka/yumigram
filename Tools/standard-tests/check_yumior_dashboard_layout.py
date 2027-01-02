#!/usr/bin/env python3
"""Exercise actual T8 dashboard arithmetic and palette. This is not Android rendering."""
from pathlib import Path
import subprocess
import tempfile
import sys

root = Path(sys.argv[1]).resolve() if len(sys.argv) > 1 else Path(__file__).resolve().parents[2]
src = root / "TMessagesProj/src/main/java"
pkg = src / "org/telegram/ui/Components/yumior"
dashboard = (src / "org/telegram/ui/YumiDashboard.java").read_text()
activity = (src / "org/telegram/ui/YumiSettingsActivity.java").read_text()
base = (src / "org/telegram/ui/ActionBar/BaseFragment.java").read_text()

# Source-entry contracts: actual views consume the executable helpers, insets
# are applied after BaseFragment's zero-extra-padding callback, not only before it.
assert "releaseFill.setColor(tokens.releaseSurface)" in dashboard
assert "releaseNameView.setTextColor(tokens.releaseInk)" in dashboard
assert "releaseStatusView.setTextColor(tokens.releaseAccent)" in dashboard
assert "YumiorDashboardLayout.releasePanelWidth(releasePanel.getWidth(), dashboardPx" in dashboard
assert "releaseCopy.setOrientation(VERTICAL)" in dashboard
assert "releaseStatusView.setMinLines(2)" in dashboard
assert dashboard.count("releaseCopy.setOrientation(") == 1
assert "release.addView(progressRow, new LayoutParams(LayoutParams.MATCH_PARENT, dp(3)))" in dashboard
assert "YumiorDashboardLayout.releaseProgressWidth(panelWidth, panelInsets, dp(120))" in dashboard
assert "releasePanel == view && view.isAttachedToWindow()" in dashboard
assert "addView(nowPlayingPanel, nowPlayingParams);" in dashboard
assert "nowPlayingParams.topMargin = dp(7);" in dashboard
assert "removeView(nowPlayingPanel)" not in dashboard
assert "java.util.Set<String> favorites = YumiSettingsRegistry.activeDashboardFavorites(" in dashboard
assert "new PinnedRow(getContext())" in dashboard
assert "YumiorDashboardLayout.pinnedStateMaxWidth(MeasureSpec.getSize(widthSpec)" in dashboard
assert "stateView.setSingleLine(false);" in dashboard
assert "YumiorHeaderContinuity.install(simpleActionBar, listView, getResourceProvider());\n        applyDockBottomInset(mSystemInsets.bottom);" in activity
assert "super.onInsets(left, top, right, bottom);\n        applyDockBottomInset(bottom);" in activity
assert "if (!hasMainTabs || listView == null) return;" in activity
assert "BaseFragmentSimpleGlass.getOverscan(Math.max(0, systemBottom)), dock)" in activity
assert "listView.setPadding(listView.getPaddingLeft(), listView.getPaddingTop()," in activity
idx = base.index("public WindowInsetsCompat onInsetsInternal(")
insets = base[idx:base.index("private int bottomInset;", idx)]
assert insets.index("BaseFragmentSimpleGlass.setListViewParams(") < insets.index("onInsets(insets.left")
assert "if (dashboard != null && presentation.showDashboard()) dashboard.refresh();" in activity
# Orbit is the primary hub; inherited quick/pinned controls and release
# transfer geometry remain available only in a real list presentation.
assert "final boolean orbitPresentation = owner.isOrbitPresentation();" in dashboard
assert "if (!orbitPresentation) {" in dashboard
assert "if (orbitPresentation) {" in dashboard
assert dashboard.index("if (orbitPresentation) {") < dashboard.index("addView(renderedOrbit, LayoutParams.MATCH_PARENT")
assert dashboard.index("addView(nowPlayingPanel, nowPlayingParams);") < dashboard.index("LinearLayout shortcutHeader")
assert "addAppearance();" not in dashboard
assert "modeButton.setMinimumHeight(dp(48));" in dashboard
assert "hubHeader.addView(modeButton, switchParams);" in dashboard
assert "2 * dp(16), 0, 0);" in dashboard

with tempfile.TemporaryDirectory() as temp:
    temp = Path(temp)
    theme = temp / "org/telegram/ui/ActionBar/Theme.java"
    theme.parent.mkdir(parents=True)
    theme.write_text("""package org.telegram.ui.ActionBar;
public class Theme {
  public interface ResourcesProvider {}
  public static int getColor(int k, ResourcesProvider p) { return 0; }
  public static final int key_windowBackgroundWhite=1,key_dialogBackground=2,key_windowBackgroundWhiteInputField=3,key_windowBackgroundWhiteBlackText=4,key_windowBackgroundWhiteGrayText=5,key_windowBackgroundWhiteBlueText=6,key_windowBackgroundWhiteGrayText4=7,key_chat_inBubbleSelected=8,key_text_RedRegular=9,key_chat_messagePanelBackground=10,key_chat_inBubble=11,key_chat_outBubble=12;
}""")
    fixture = temp / "Test.java"
    fixture.write_text("""import org.telegram.ui.Components.yumior.YumiorTokens;
import org.telegram.ui.Components.yumior.YumiorDashboardLayout;
import java.util.Random;
public class Test {
 static int checks, oldLow;
 static void check(boolean ok) { checks++; if (!ok) throw new AssertionError("assertion " + checks); }
 static void palette(int bg,int dialog,int primary,int secondary,int accent,int outline,int error) {
   YumiorTokens t=YumiorTokens.fromColors(bg,dialog,primary,secondary,accent,outline,error);
   // Recreate exact T7 pill fill and old ink choices, then exercise T8 roles.
   int oldFill=YumiorTokens.mix(t.hero,t.heroAccent,.08);
   check(t.releaseSurface==oldFill);
   if(YumiorTokens.contrast(t.heroInk,oldFill)<4.5 || YumiorTokens.contrast(t.heroAccent,oldFill)<4.5) oldLow++;
   check(YumiorTokens.contrast(t.releaseInk,t.releaseSurface)>=4.5);
   check(YumiorTokens.contrast(t.releaseAccent,t.releaseSurface)>=4.5);
 }
 public static void main(String[] args) {
   palette(0xff141f29,0xff192631,0xffffffff,0xff8295a7,0xff2799ed,0xff7f8792,0xffee6666);
   palette(0xff000000,0xff121212,0xffffffff,0xffaaaaaa,0xff9ade52,0xff777777,0xffff7777);
   palette(0xff322b37,0xff443948,0xfff8f5ff,0xffaca2b0,0xffaa92ed,0xff9a8cbb,0xfff84670);
   palette(0xfffafafa,0xffffffff,0xff151515,0xff818181,0xffb27acc,0xff777777,0xff993333);
   Random r=new Random(294);
   for(int i=0;i<5000;i++) palette(r.nextInt()|0xff000000,r.nextInt(),r.nextInt(),r.nextInt(),r.nextInt(),r.nextInt(),r.nextInt());
   check(oldLow>0);
   // A narrow or split-window pane can have less room than the fallback screen width.
   check(YumiorDashboardLayout.inlineHeader(393,1f));
   check(!YumiorDashboardLayout.inlineHeader(320,1f));
   check(!YumiorDashboardLayout.inlineHeader(393,1.3f));
   check(!YumiorDashboardLayout.inlineHeader(800,Float.NaN));
   for(int w=160;w<1000;w++) for(float scale:new float[]{1f,1.1f,1.19f,1.2f,1.3f,2f}) {
     if(YumiorDashboardLayout.inlineHeader(w,scale)) {
       check(scale<1.2f&&w>=360);
       check(w-32-YumiorDashboardLayout.IDENTITY_DP-YumiorDashboardLayout.HEADER_GAP_DP>=155);
     }
   }
   check(YumiorDashboardLayout.releasePanelWidth(164,375,32,56,56)==164);
   check(YumiorDashboardLayout.releasePanelWidth(0,375,32,56,56)==231);
   check(YumiorDashboardLayout.releasePanelWidth(0,900,96,168,168)==468);
   check(YumiorDashboardLayout.releasePanelWidth(0,40,32,56,56)==0);
   check(YumiorDashboardLayout.releaseTextWidth(164,0,28)==136);
   check(YumiorDashboardLayout.releaseTextWidth(16,0,28)==0);
   check(YumiorDashboardLayout.releaseProgressWidth(60,0,120)==60);
   check(YumiorDashboardLayout.releaseProgressWidth(230,0,120)==120);
   check(YumiorDashboardLayout.releaseProgressWidth(6,12,120)==0);
   // Keep the title's majority of space after physical padding and the mirrored gap.
   check(YumiorDashboardLayout.pinnedStateMaxWidth(320,12,12,10)==114);
   check(YumiorDashboardLayout.pinnedStateMaxWidth(412,12,12,10)==151);
   check(YumiorDashboardLayout.pinnedStateMaxWidth(40,12,12,16)==0);
   check(YumiorDashboardLayout.pinnedStateMaxWidth(Integer.MAX_VALUE,0,0,0)==858993458);
   for(int w=280;w<=620;w+=5) for(int pads : new int[]{0,12,24,48}) for(int g : new int[]{0,10,20,40}) {
     int content=Math.max(0,w-pads*2-g);
     int cap=YumiorDashboardLayout.pinnedStateMaxWidth(w,pads,pads,g);
     check(cap>=0 && cap*5<=content*2 && content-cap>0);
   }
   // Native list overscan plus actual bottom inset, once, plus tab reserve.
   check(YumiorDashboardLayout.bottomPadding(24,24,68)==116);
   check(YumiorDashboardLayout.bottomPadding(24,24,68)==116); // repeat is not cumulative
   check(YumiorDashboardLayout.bottomPadding(0,48,68)==116);
   check(YumiorDashboardLayout.bottomPadding(24,24,0)==48); // tablet side rail
   check(YumiorDashboardLayout.bottomPadding(-1,-1,-1)==0);
   check(YumiorDashboardLayout.bottomPadding(Integer.MAX_VALUE,1,1)==Integer.MAX_VALUE);
   System.out.printf("PASS %d dashboard checks; reproduced old pill contrast failure in %d palettes.%n", checks,oldLow);
 }
}""")
    subprocess.run(["java", "-m", "jdk.compiler/com.sun.tools.javac.Main", "-d", str(temp),
                    str(theme), str(src / "org/telegram/messenger/yumigram/style/ThemeRoles.java"),
                    str(pkg / "YumiorTokens.java"), str(pkg / "YumiorDashboardLayout.java"), str(fixture)], check=True)
    subprocess.run(["java", "-cp", str(temp), "Test"], check=True)
