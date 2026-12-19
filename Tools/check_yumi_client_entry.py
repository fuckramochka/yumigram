"""Keep the branded host row independent from navigation and the shared Settings factory."""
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
assert row.count("listView.clickItem(") == 1
assert "setOnClickListener" not in row and "setOnTouchListener" not in row
assert "settings_features" not in row and "SharedPreferences" not in row

labels = {
    "values": ("Yumi", "Client settings"),
    "values-ru": ("Юми", "Настройки клиента"),
    "values-uk": ("Юмі", "Налаштування клієнта"),
}
for tag, (title, summary) in labels.items():
    folder = main / "res" / tag
    types = {"YumiClientEntryTitle": title, "YumiClientEntrySubtitle": summary}
    actual = {}
    for p in folder.glob("*.xml"):
        for n in ET.parse(p).getroot().findall("string"):
            k = n.attrib.get("name")
            if k in types:
                assert k not in actual, f"duplicate {tag}/{k}"
                actual[k] = n.text
    assert actual == types, f"wrong {tag} resource content"

adapter = (ui / "Components/UniversalRecyclerView.java").read_text()
assert "UItem item = adapter.getItem(position);" in adapter
assert "onClick.run(item, view, position, x, y);" in adapter
print("PASS: exactly one host ID 99, unchanged canonical click and search, shared ID 23 unchanged, EN/RU/UK, native pointer vs keyboard/accessibility routes")
