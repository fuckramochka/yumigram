"""Verify settings-only TIDE hub source routes and responsive bounds; not Android rendering."""
from pathlib import Path
import subprocess
import os
import sys
import tempfile

root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[1]
ui = root / "TMessagesProj/src/main/java/org/telegram/ui"
now = (ui / "YumiDashboard.java").read_text()
owner = (ui / "YumiSettingsActivity.java").read_text()

def method(text, signature):
    start = text.index(signature)
    i = text.index("{", start) + 1
    depth = 1
    while depth:
        depth += (text[i] == "{") - (text[i] == "}")
        i += 1
    return text[start:i]

# Visual criteria replace only the original Yumi-only presentation checks.
for source in (
    "tokens = YumiorTokens.resolve(owner.getResourceProvider());",
    "setBackgroundColor(tokens.surface);",
    "hero.setBackgroundColor(tokens.hero)",
    "YumiorStyle.seam(tokens, YumiorGeometry.HUB, LocaleController.isRTL)",
    "paintTarget(release, () -> tokens.heroInk, 24)",
    "paintTarget(tile, () -> tokens.accent, 18)",
    "paintTarget(edit, () -> tokens.heroInk, 24)",
    "target.setMinimumHeight(dp(48));",
    "android.R.attr.state_focused",
    "focus.setStroke(dp(2), focusInk)",
    "android.R.attr.state_pressed",
    "LocaleController.isRTL",
    "target.setLayoutDirection(View.LAYOUT_DIRECTION_LTR)",
    "if (!rtl) target.addView(icon, dp(24), dp(24));",
    "if (rtl) target.addView(icon, dp(24), dp(24));",
    "getResources().getConfiguration().fontScale",
    "getResources().getConfiguration().screenWidthDp",
    "copy.addView(label, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);",
    "copy.addView(summary, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);",
    "addQuietDivider();",
    "tile.setContentDescription(getString(labels[action])",
    "release.setOnClickListener(v -> owner.openDashboardUpdate());",
    "edit.setOnClickListener(v -> editSlot());",
    "tile.setOnClickListener(v -> owner.openShortcut(action, v));",
    "tile.setOnLongClickListener",
    "tile.setOnDragListener",
    "tile.setMinimumHeight(dp(stacked ? 56 : 80))",
    "private final int[] slots = new int[3]",
    "nowPlayingRow.addView(nowPlayingToggle, dp(48), dp(48))",
    "new LayoutParams(LayoutParams.MATCH_PARENT, dp(48))",
    "owner.openStylePreview(style)",
    "owner.openThemeSettings()",
    "UiStyleManager.scaledTextSize(size)",
):
    assert source in now, source
for source in (
    "listView.adapter.setYumiTideControlsEnabled(true);",
    "YumiorPageDecoration.flatten(listView);",
    "if (!owner.isSettingsAccountCurrent())",
    "YumiInterfaceSettingsActivity.forStylePreview(style)",
    "new ThemeActivity(ThemeActivity.THEME_TYPE_BASIC)",
):
    assert source in (owner + now), source
for route in ("void openDashboardUpdate()", "void openStylePreview(", "void openThemeSettings()"):
    body = method(owner, route)
    assert body.index("isSettingsAccountCurrent()") < body.index("presentFragment("), route
assert "YumiorHeaderContinuity.install(simpleActionBar, listView, getResourceProvider());" in owner
assert "return YumiorPageDecoration.providerFor(listView, getResourceProvider());" in owner
assert "UserBadgeSpan.showGallery(host, tideProvider())" in owner
assert "UserBadgeSpan.showGallery(view, tideProvider())" in owner
assert "new org.telegram.ui.ActionBar.AlertDialog.Builder(getParentActivity())" not in owner
assert "new AlertDialog.Builder(getContext())" not in now
assert ".whiteSectionStart(" not in owner and ".whiteSectionEnd(" not in owner
assert "setCurrent(" not in method(now, "private void addAppearance()")
assert "removeAllViews" not in method(now, "@Override public void updateColors()")
assert "refresh()" not in method(now, "@Override public void updateColors()")
assert "for (Runnable apply : paletteBindings) apply.run()" in now
assert "samePalette(tokens, next) && raw == activeThemeAccent" in now
assert "hero.addView(heroActions, heroActionsParams);" in now
assert "heroActions.addView(edit, editParams);" in now
assert "quickRowParams.topMargin" not in now
assert "addView(seam, LayoutParams.MATCH_PARENT, dp(48))" in now
assert "compactStyleRowFits(shortLabels, styles, active)" in now
assert "widthDpForBounds(getWidth(), getResources().getDisplayMetrics().density" in now
assert "renderedWidthDp = dashboardWidthDp();" in method(now, "void refresh()")
assert "renderedWidthDp != dashboardWidthDp()) refresh();" in method(now, "@Override protected void onSizeChanged(")
assert "widthRefreshPending" in method(now, "@Override protected void onSizeChanged(")
assert "getString(compact ? shortLabels[i] : styleLabels[i])" in now
assert "button.setContentDescription(getString(styleLabels[i])" in now
assert 'simpleActionBar.setTitle(YumiLocale.getString(R.string.Settings));' in owner
assert 'androidx.core.view.ViewCompat.setAccessibilityPaneTitle(fragmentView, getTitle());' in owner
assert 'return YumiLocale.getString(R.string.YumiSettings);' in method(owner, "protected CharSequence getTitle()")
assert "protected boolean useFadeDrawableForActionBar() {\n        return false;" in owner
assert "setYumiTideNavigationIds(ID_MENU_INTERFACE, ID_MENU_PLAYER," in owner
assert "listView.adapter.setYumiTideResetHeadersEnabled(true);" in owner
assert "listView.adapter.setYumiTideGroupedRowsEnabled(true);" in owner
assert "setAccessibilityHeading(brandTitle, true)" in now
assert 'brandTitle.setContentDescription("Yumior · " + getString(R.string.YumiSettings))' in now
assert "YumiTideAccentTheme" in now
assert "YumiTideCheckShort" in now
assert "hero.addView(brand, dp(28), dp(28));" in now
assert 'text("Yumior", 24, false)' in now
assert "YumiorStyle.drop(tokens.quickSurface)" not in now
assert "tile.setBackground(" not in now
assert "stacked ? getString(labels[action]) : compactLabel(action), 14" in now
assert "effectiveTextScale()) || !compactQuickLabelsFit()" in now
assert "quickLabelsFit(available, dp(6) + dp(2), widths)" in now
assert "measure.measureText(compactLabel(slots[i]))" in now
assert "new LayoutParams(dp(76), dp(30))" in now
assert "dp(24), dp(24), Gravity.CENTER" in now
assert "glyphRow.addView(dragHandle, handleBounds)" in now
assert "handleBounds.leftMargin = dp(4)" in now
assert "handleBounds.rightMargin = dp(4)" in now
assert "tile.addView(label, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT)" in now
assert "text(stacked ? value(action) : compactValue(action), 12, false)" in now
assert 'tile.setContentDescription(getString(labels[action]) + ", " + value(action)' in now
assert "new android.graphics.drawable.InsetDrawable(fill, 0, dp(4), 0, dp(4))" in now
assert "button.setIncludeFontPadding(!compact);" in now
assert "label.setIncludeFontPadding(stacked);" in now
compact_state = method(now, "private String compactValue(")
for source in ("YumiConfig.isAiEnabled()", "YumiConfig.isLocalAi()", "UiStyleManager.getCurrent()",
               "YumiConfig.isEqualizerEnabled()", "R.string.YumiTideQuickBadgeStyles"):
    assert source in compact_state, source
for locale in ("values", "values-uk", "values-ru", "values-de"):
    strings = (root / "TMessagesProj/src/main/res" / locale / "strings.xml").read_text()
    assert strings.count('name="Settings"') == 1, locale
    for name in ("YumiTideQuickAI", "YumiTideQuickCloud", "YumiTideQuickEqualizer", "YumiTideQuickBadgeStyles", "YumiTideQuickBadges", "YumiTideQuickManage"):
        assert strings.count('name="' + name + '"') == 1, (locale, name)
assert '+ ", " + fullStatus' in now
assert "releaseFitsInline(available, measured, textScale)" in now
assert "ThemeRoles.resolve(owner.getResourceProvider()).accent" in now

assert ".apply()" not in method(now, "private void addAppearance()")
assert "InterfaceStyle.STANDARD_TELEGRAM, InterfaceStyle.MD3_PIXEL," in now
assert "InterfaceStyle.LIQUID_GLASS_IOS, InterfaceStyle.YUMI" in now

# Audit exact surviving source behavior when comparing to a baseline. Appearance,
# responsive reflow, reduced-motion drag decoration, and explicit new owner
# guards are the intentional exceptions. Do not weaken action checks.
if len(sys.argv) > 2:
    before = Path(sys.argv[2]).read_text()
    for signature in (
        "private void loadSlots()", "static String style()", "private String value(",
        "private boolean canPollReleaseStatus()", "void stopReleaseStatusPolling()",
        "void updateReleaseStatusPolling(", "@Override protected void onVisibilityChanged(",
        "@Override protected void onWindowVisibilityChanged(",

        "private void setNowPlayingCover(", "private void toggleNowPlaying()",
        "boolean toggleFavorite(", "boolean isFavorite(", "boolean hasCustomPreferences()",
        "void resetPreferences()", "boolean matchesPreferences(", "private void editSlot()",
        "private void choose(",
    ):
        before_method = method(before, signature)
        now_method = method(now, signature)
        if "owner.tideProvider()" not in before_method:
            now_method = now_method.replace("new AlertDialog.Builder(getContext(), owner.tideProvider())",
                                            "new AlertDialog.Builder(getContext())")
        assert before_method == now_method, signature
    # T4 alters only status presentation (idle short label with truthful full
    # accessibility status and measured layout). Download/status source stays.
    old_release = method(before, "private void bindReleaseStatus()")
    new_release = method(now, "private void bindReleaseStatus()")
    def between(s, start, end):
        a=s.index(start)
        return s[a:s.index(end,a+len(start))]
    # Compare only unchanged update selection and idle release resolution.
    # Active progress presentation now has independent executable source coverage.
    assert between(old_release, "YumiUpdateManager.UpdateInfo latest", "        }\n") == between(
        new_release, "YumiUpdateManager.UpdateInfo latest", "        }\n")
    assert between(old_release, "String status = latest", "releaseStatusView.setText(status);" if "String fullStatus;" not in old_release else "fullStatus = status;") == between(
        new_release, "String status = latest", "fullStatus = status;")
    # T3 adds exact bound track identity assignments only; the established
    # player binder's remaining presentation and state behavior must match.
    binder = method(now, "private void bindNowPlaying()")
    assert "            nowPlayingBoundTrack = null;\n            nowPlayingSeekTrack = null;\n" in binder
    assert "        nowPlayingBoundTrack = track;\n" in binder
    old_binder = method(before, "private void bindNowPlaying()")
    if "nowPlayingBoundTrack" not in old_binder:
        binder = binder.replace("            nowPlayingBoundTrack = null;\n            nowPlayingSeekTrack = null;\n", "").replace(
            "        // Invalidate the original drag even if the playlist later cycles\n"
            "        // back to precisely the same MessageObject before touch release.\n"
            "        // Keep the tracking flag until release so remaining touch moves\n"
            "        // cannot be mistaken for direct accessibility/keyboard actions.\n"
            "        if (nowPlayingSeeking && nowPlayingBoundTrack != track) nowPlayingSeekTrack = null;\n"
            "        nowPlayingBoundTrack = track;\n", "")
    # Preserve account/track eligibility, cover selection, seek progress and
    # native pause glyph. Only identical-text rebinding is intentionally changed.
    for statement in (
        "track == null || track.currentAccount != owner.getCurrentAccount() || !track.isMusic()",
        "setNowPlayingCover(null);",
        "nowPlayingPanel.setVisibility(View.GONE);",
        "String title = track.getMusicTitle();",
        "String artist = track.getMusicAuthor();",
        "setNowPlayingCover(cover);",
        "if (!nowPlayingSeeking) nowPlayingProgress.setProgress(",
        "boolean paused = MediaController.getInstance().isMessagePaused();",
        "nowPlayingGlyph.setPause(!paused",
        "nowPlayingPanel.setVisibility(View.VISIBLE);",
    ):
        assert statement in binder and statement in old_binder, statement
    def drag_actions(source):
        start = source.index("            tile.setOnLongClickListener")
        end = source.index("            LayoutParams lp = stacked", start)
        return "\n".join(line.strip() for line in source[start:end].splitlines()
                           if line.strip() and "target.setScale" not in line)
    assert drag_actions(before) == drag_actions(now), "surviving drag reorder actions"
    # Retired legacy badge drawable import replaced with static vector artwork only.
    assert "import com.exteragram.messenger.badges.YumiBadgeDrawable;" not in now
    if len(sys.argv) > 3:
        old_owner = Path(sys.argv[3]).read_text()
        for signature in (
            "protected void fillItems(", "protected void onClick(", "protected boolean onLongClick(",
            "boolean isSettingsAccountCurrent()", "void openShortcut(", "void openSetting(",
            "public void onFragmentDestroy()", "@Override public void onResume()",
            "@Override public void onPause()", "private void confirmResetSection(",
            "private void updateSettingsList()",
        ):
            old_method = method(old_owner, signature)
            new_method = method(owner, signature)
            if "tideProvider()" not in old_method:
                new_method = new_method.replace("Builder(getParentActivity(), tideProvider())",
                                                "Builder(getParentActivity())").replace(
                    "UserBadgeSpan.showGallery(host, tideProvider())", "UserBadgeSpan.showGallery(host)").replace(
                    "UserBadgeSpan.showGallery(view, tideProvider())", "UserBadgeSpan.showGallery(view)")
            assert old_method == new_method, signature

# Compile and exercise the precise production reflow functions, not a Python
# duplicate. Widths are dp, fontScale includes Android and Yumi profile scale.
java = """public class Check {
  static class YumiorTokens {
    int surface,hero,ink,secondaryInk,heroInk,accent,onAccent,divider,
        controlOutline,quickSurface,quickInk,heroAccent,quickAccent,seam;
  }
""" + method(now, "static int widthDpForBounds(") + "\n" + method(now, "static boolean compactStylesFit(") + "\n" + method(now, "static boolean quickLabelsFit(") + "\n" + method(now, "static boolean releaseFitsInline(") + "\n" + method(now, "static boolean samePalette(") + "\n" + method(now, "static int styleColumnsForWidth(") + "\n" + method(now, "static boolean stackShortcutsForWidth(") + """
  static class WidthBase {
    protected void onSizeChanged(int w,int h,int oldw,int oldh) {}
  }
  static class WidthOwner {
    boolean current=true;
    boolean isDashboardPollingCurrent(WidthDashboard d){return current;}
  }
  static class WidthDashboard extends WidthBase {
    int renderedWidthDp=393, actualWidth=393, refreshes;
    boolean widthRefreshPending, attached=true;
    WidthOwner owner=new WidthOwner();
    java.util.ArrayList<Runnable> posts=new java.util.ArrayList<>();
    int dashboardWidthDp(){return actualWidth;}
    boolean isAttachedToWindow(){return attached;}
    boolean post(Runnable r){posts.add(r);return true;}
    void refresh(){refreshes++;renderedWidthDp=actualWidth;}
    void change(int next){int previous=actualWidth;actualWidth=next;onSizeChanged(next,844,previous,844);}
    void run(){var copy=new java.util.ArrayList<>(posts);posts.clear();for(var r:copy)r.run();}
    """ + method(now, "@Override protected void onSizeChanged(") + """
  }
  public static void main(String[] args) {
    int checks=0;
    WidthDashboard dashboard=new WidthDashboard();
    dashboard.change(393);
    if(!dashboard.posts.isEmpty())throw new AssertionError("identical width");
    dashboard.change(320);dashboard.change(360);
    if(dashboard.posts.size()!=1)throw new AssertionError("coalesce size changes");
    dashboard.run();
    if(dashboard.refreshes!=1||dashboard.renderedWidthDp!=360||dashboard.widthRefreshPending)
        throw new AssertionError("refresh once at final width");
    dashboard.change(360);
    if(!dashboard.posts.isEmpty())throw new AssertionError("no layout refresh loop");
    dashboard.change(640);dashboard.owner.current=false;dashboard.run();
    if(dashboard.refreshes!=1||dashboard.widthRefreshPending)throw new AssertionError("stale owner");
    dashboard.owner.current=true;dashboard.change(393);dashboard.attached=false;dashboard.run();
    if(dashboard.refreshes!=1||dashboard.widthRefreshPending)throw new AssertionError("detached");
    dashboard.attached=true;dashboard.change(0);
    if(!dashboard.posts.isEmpty())throw new AssertionError("zero width");
    checks+=7;
    YumiorTokens p=new YumiorTokens(), q=new YumiorTokens();
    if(!samePalette(p,q) || samePalette(null,q) || samePalette(p,null))
      throw new AssertionError("palette equality");
    for (var field:YumiorTokens.class.getDeclaredFields()) {
      try {
        field.setInt(q, 1);
        if(samePalette(p,q)) throw new AssertionError("missed theme token "+field.getName());
        field.setInt(q, 0);
        if(!samePalette(p,q)) throw new AssertionError("identical theme");
        checks+=2;
      } catch(IllegalAccessException ex) { throw new AssertionError(ex); }
    }
    checks+=3;
    for(int w=160;w<=1200;w++){
      for(float scale:new float[]{1f,1.1f,1.25f,1.3f,2f}) {
        float[] widths={56*scale,30*scale,73*scale,39*scale};
        boolean fits=compactStylesFit(w,52,16,widths);
        if(fits) {
          if(w/4<52) throw new AssertionError("compact target");
          for(float v:widths) if(v+16>w/4) throw new AssertionError("compact overflow");
        } else {
          boolean all=w/4>=52;
          for(float v:widths)all &= v+16<=w/4;
          if(all)throw new AssertionError("unexpected compact fallback");
        }
        boolean release=releaseFitsInline(w,130*scale,scale);
        if(release!=(scale<1.3f && 130*scale<=w))throw new AssertionError("release reflow");
        checks+=2;
      }
    }
    if(!quickLabelsFit(349,8,new float[]{74,40,91}))throw new AssertionError("localized full labels");
    if(!quickLabelsFit(349,8,new float[]{108,10,0}))throw new AssertionError("exact safe tile boundary");
    if(quickLabelsFit(349,8,new float[]{108.01f,40,51}) || quickLabelsFit(349,8,new float[]{18,40,Float.NaN})
       || quickLabelsFit(349,8,new float[]{18,40,51,10}) || quickLabelsFit(8,8,new float[]{0,0,0}))
       throw new AssertionError("uniform stacked fallback");
    if(!quickLabelsFit(306,8,new float[]{94,40,51}) || quickLabelsFit(306,8,new float[]{94.01f,40,51}))
       throw new AssertionError("narrow phone boundary");
    checks+=7;
    if(!compactStylesFit(361,52,16,new float[]{56,30,73,39}))throw new AssertionError("normal sample fits");
    if(compactStylesFit(361,52,16,new float[]{56,30,121,39}))throw new AssertionError("long label fallback");
    if(compactStylesFit(361,52,16,new float[]{56,30,Float.NaN,39}))throw new AssertionError("invalid width");
    if(releaseFitsInline(200,Float.NaN,1f) || releaseFitsInline(200,100,1.5f))throw new AssertionError("invalid / large release");
    checks+=4;
    if(widthDpForBounds(480,2f,800)!=240 || widthDpForBounds(0,2f,800)!=800
      || widthDpForBounds(1,Float.NaN,390)!=390 || widthDpForBounds(777,2f,390)!=388)
        throw new AssertionError("actual pane bounds preference");
    checks+=4;
    for (int w=240;w<=1200;w++) {
      for(float scale:new float[]{1f,1.1f,1.2f,1.299f,1.3f,1.5f,2f,2.6f}) {
        int c=styleColumnsForWidth(w,scale);
        if(c!=1 && c!=2 && c!=4) throw new AssertionError("orphan style cells");
        if(scale>=1.3f && c!=1) throw new AssertionError("large font");
        if(c>1 && (w-32) / c < 135*Math.max(1f,scale)) throw new AssertionError("narrow label");
        if(c==4 && w<600) throw new AssertionError("4 styles on phone");
        boolean stack=stackShortcutsForWidth(w,scale);
        if((w<350||scale>=1.3f)&&!stack) throw new AssertionError("shortcut fallback");
        if(!stack && (w-32-12)/3 < 48) throw new AssertionError("touch width");
        checks+=6;
      }
    }
    System.out.println("PASS "+checks+" source-exact TIDE responsive bound assertions");
  }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    path=Path(tmp)/"Check.java"
    path.write_text(java)
    subprocess.run([os.environ.get("JAVAC","javac"),str(path)],check=True)
    subprocess.run(["java","-cp",tmp,"Check"],check=True)
print("PASS: TIDE visual wiring, native preview/update/theme routes, focus/RTL, 48dp and surviving actions")
