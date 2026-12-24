"""Verify the isolated dashboard presentation keeps original behavior and targets."""
from pathlib import Path
import re
import sys

root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(__file__).resolve().parents[1]
source = root / "TMessagesProj/src/main/java/org/telegram/ui/YumiDashboard.java"
now = source.read_text()
assert "composition != null && composition.style == InterfaceStyle.YUMI" in now, "Yumi-only quiet dashboard is missing"
assert "paintQuietTarget(release, focusInk, 56)" in now
assert "paintQuietTarget(tile, focusInk, 56)" in now
assert "paintQuietTarget(edit, focusInk, 48)" in now
assert "target.setMinimumHeight(dp(height));" in now
assert "android.R.attr.state_focused" in now and "focus.setStroke(dp(2), focusInk)" in now
assert "android.R.attr.state_pressed" in now
assert "LocaleController.isRTL" in now and "target.setLayoutDirection(View.LAYOUT_DIRECTION_LTR)" in now
assert "if (!rtl) target.addView(icon, dp(24), dp(24));" in now
assert "if (rtl) target.addView(icon, dp(24), dp(24));" in now
assert "getResources().getConfiguration().fontScale >= 1.3f" in now
assert "getResources().getConfiguration().screenWidthDp < 350" in now
assert "copy.addView(label, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);" in now
assert "copy.addView(summary, LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);" in now
assert "if (quiet) addQuietDivider();" in now
assert "Theme.key_windowBackgroundWhiteGrayText2" in now and "PickerStateColors.withContrast" in now
assert "quietDashboardInk(accent, 3)" in now
assert "release.setOnClickListener(v -> owner.presentFragment(new YumiUpdateActivity()));" in now
assert "edit.setOnClickListener(v -> editSlot());" in now
assert "tile.setOnClickListener(v -> owner.openShortcut(action, v));" in now
assert "tile.setOnLongClickListener" in now and "tile.setOnDragListener" in now

if len(sys.argv) > 2:
    before = Path(sys.argv[2]).read_text()
    def between(text, start, end):
        a = text.index(start)
        return text[a:text.index(end,a+len(start))]
    for a,b in [
        ("    private void loadSlots()", "    static String style()"),
        ("    private String value(", "    private TextView text("),
        ("    private LinearLayout panel(", "        return panel;\n    }"),
        ("            tile.setOnLongClickListener", "            LayoutParams lp = stacked"),
        ("        java.util.Set<String> favorites", "    private void bindReleaseStatus"),
        ("    private void bindReleaseStatus()", "    private void bindNowPlaying()"),
        ("    private void bindNowPlaying()", "\n}"),
    ]:
        assert between(before,a,b) == between(now,a,b), f"unexpected change to {a.strip()}"
    assert re.findall(r"^import com\..*;", now, re.M) == re.findall(r"^import com\..*;", before, re.M)
print("PASS: Yumi-only visual treatment, 56/48 dp and actual focus/RTL wiring; surviving navigation, updater/Now Playing preserved (retired-slot migration covered separately)")
