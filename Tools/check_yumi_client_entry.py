"""Keep the branded host row independent from navigation and the shared Settings factory."""
from fnmatch import fnmatchcase
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

top = Path(__file__).resolve().parents[1]
root = Path(sys.argv[1]) if len(sys.argv) > 1 else top
main = root / "TMessagesProj/src/main"
ui = main / "java/org/telegram/ui"
host = (ui / "SettingsActivity.java").read_text()
old = ("        items.add(SettingCell.Factory.of(99, 0xFF8A2BE2, 0xFF4A00E0, "
       "R.drawable.settings_features, org.telegram.messenger.yumigram.util.YumiLocale.getString("
       "R.string.YumiSettings), org.telegram.messenger.yumigram.util.YumiLocale.getString(R.string.YumiSettingsInfo)));")
entry = "        items.add(YumiClientSettingsCell.Factory.createItem());"
assert host.count(entry) == 1, "the branded host row is missing"
assert old not in host
assert "SettingCell.Factory.of(23, IconBackgroundColors.PURPLE.top, IconBackgroundColors.PURPLE.bottom," \
       " R.drawable.settings_features, getString(R.string.TelegramFeatures))" in host
assert host.count("case 99:") == 1
assert re.search(r"case 99:\s*presentSettingFragment\(new YumiSettingsActivity\(\)\);\s*break;",host)
if len(sys.argv) > 2:
    baseline = Path(sys.argv[2])
    before = (baseline / "TMessagesProj/src/main/java/org/telegram/ui/SettingsActivity.java").read_text()
    assert host.replace(entry,old,1) == before, "the host changed beyond replacing the single row"
    for name in ("ProfileActivity.java","YumiSettingsActivity.java","YumiInterfaceSettingsActivity.java",
                 "YumiGhostSettingsActivity.java","Components/RecyclerListView.java","Components/UniversalAdapter.java",
                 "Components/UniversalRecyclerView.java"):
        assert (ui / name).read_bytes() == (baseline / "TMessagesProj/src/main/java/org/telegram/ui" / name).read_bytes(), name
    assert (main / "res/drawable/settings_features.xml").read_bytes() == (
           baseline / "TMessagesProj/src/main/res/drawable/settings_features.xml").read_bytes()

row = (ui / "YumiClientSettingsCell.java").read_text()
factory = row.split("class Factory extends", 1)[1]
assert re.search(
    r"row\.setLayoutParams\(new RecyclerView\.LayoutParams\("
    r"LayoutParams\.MATCH_PARENT,\s*LayoutParams\.WRAP_CONTENT\)\);\s*return row;",
    factory,
), "ID 99 must fill the vertical RecyclerView's width without fixing its height"
for requirement in (
    "private static final int ITEM_ID = 99;",
    "setClickable(false);",
    "Button.class.getName()",
    "setMinimumHeight(dp(56));",
    "TypedValue.COMPLEX_UNIT_SP",
    "setMaxLines(Integer.MAX_VALUE);",
    "setEllipsize(null);",
    "arrange(LocaleController.isRTL);",
    "AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK",
    "action == AccessibilityNodeInfo.ACTION_CLICK ? performClick()",
    "matched && !event.isCanceled() && isFocused()",
    "event.getRepeatCount() == 0",
    "row.getParent() != listView",
    "!row.isAttachedToWindow()",
    "listView.getAdapter() != adapter",
    "position == RecyclerView.NO_POSITION",
    "current.id != ITEM_ID",
    "!current.instanceOf(Factory.class)",
    "listView.clickItem(row, position);",
):
    assert requirement in row, requirement
# TIDE is a visual-only glyph: cached organic path, same tap/navigation semantics.
mark = row.split("private static final class Mark extends View", 1)[1].split("public static final class Factory", 1)[0]
assert "private final Path tideMark = new Path();" in mark
assert mark.count("tideMark.cubicTo(") == 4
assert "tideMark.close();" in mark
draw = mark.split("protected void onDraw(Canvas canvas)", 1)[1]
assert "canvas.drawPath(tideMark, paint);" in draw
assert "new Path(" not in draw and "tideMark.reset(" not in draw

assert row.count("listView.clickItem(") == 1
assert "setOnClickListener" not in row and "setOnTouchListener" not in row
assert "settings_features" not in row and "SharedPreferences" not in row

labels = {
    "values": ("Yumi", "Client settings"),
    "values-ru": ("Юми", "Настройки клиента"),
    "values-uk": ("Юмі", "Налаштування клієнта"),
}
# Standalone keeps only the zz Android resource locale; production translations
# have to enter Telegram's ID map/dictionaries and be read by LocaleController.
plugin = (root / "buildSrc/src/main/kotlin/org/telegram/plugin/TelegramBuildAppPlugin.kt").read_text()

def module_inputs(method, suffix):
    source = re.search(
        rf'{method}\.from\(\s*telegramModule\.fileTree\("src/main/res{suffix}"\)\s*\{{\s*include\(([^)]*)\)',
        plugin)
    assert source is not None, f"cannot find Telegram string inputs: {method}"
    return tuple(re.findall(r'"([^"]+)"', source[1]))

default_inputs = module_inputs("stringsXml", "/values")
translated_inputs = module_inputs("localizationFiles", "")
for tag, (title, summary) in labels.items():
    folder = main / "res" / tag
    types = {"YumiClientEntryTitle": title, "YumiClientEntrySubtitle": summary}
    actual = {}
    packaged = {}
    for p in sorted(folder.glob("*.xml")):
        if tag == "values":
            selected = any(fnmatchcase(p.name, glob) for glob in default_inputs)
        else:
            selected = any(fnmatchcase(f"{tag}/{p.name}", glob) for glob in translated_inputs)
        for n in ET.parse(p).getroot().findall("string"):
            k = n.attrib.get("name")
            if k in types:
                assert k not in actual, f"duplicate {tag}/{k}"
                actual[k] = n.text
                if selected:
                    packaged[k] = n.text
    assert actual == types, f"wrong {tag} resource content"
    assert packaged == types, f"{tag} labels are excluded from the generated localization assets"

for target, key in (("text", "YumiClientEntryTitle"), ("subtext", "YumiClientEntrySubtitle")):
    assert f"item.{target} = LocaleController.getString(R.string.{key});" in row, (
        "host row bypasses the APK's packed locale resolver")

adapter = (ui / "Components/UniversalRecyclerView.java").read_text()
assert "UItem item = adapter.getItem(position);" in adapter
assert "onClick.run(item, view, position, x, y);" in adapter
print("PASS: exactly one host ID 99, unchanged canonical click and search, shared ID 23 unchanged, EN/RU/UK production locale inputs and runtime resolver, native pointer vs keyboard/accessibility routes, row fills host width")
