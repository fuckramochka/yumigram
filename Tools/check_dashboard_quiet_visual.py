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
    "YumiorStyle.drop(tokens.quickSurface)",
    "paintTarget(release, () -> tokens.heroInk, 24)",
    "paintTarget(tile, () -> stacked ? tokens.quickAccent : tokens.accent, 28)",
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
    "tile.setMinimumHeight(dp(stacked ? 56 : 96))",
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
assert "YumiorHeaderContinuity.install(simpleActionBar, getResourceProvider());" in owner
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
assert "hero.addView(quickHeader" in now
assert "quickRowParams.topMargin = -dp(10)" in now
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
        "private void bindReleaseStatus()",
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
    assert binder == old_binder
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
""" + method(now, "static boolean samePalette(") + "\n" + method(now, "static int styleColumnsForWidth(") + "\n" + method(now, "static boolean stackShortcutsForWidth(") + """
  public static void main(String[] args) {
    int checks=0;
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
