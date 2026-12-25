"""Check interface-only settings grouping and intentional search targets."""
import re
import xml.etree.ElementTree as ET
from pathlib import Path

root = Path(__file__).resolve().parents[1]
app = root / "TMessagesProj/src/main"
text = (app / "java/org/telegram/ui/YumiInterfaceSettingsActivity.java").read_text()
guard = "else if (currentStyle != InterfaceStyle.STANDARD_TELEGRAM) {"
section = text.split(guard, 1)[1].split("R.string.YumiProfileHeader)));", 1)[0]
groups = re.findall(
    r"asHeader\(YumiLocale.getString\(R.string.(\w+)\)\)|"
    r"(?:radioStyle|asCheck)\((ID_[A-Z_]+),", section)
expected = [
    "YumiVariantCustomization", "ID_REDUCED_MOTION", "YumiChatListDensity", "ID_DENSITY_COMPACT",
    "ID_DENSITY_COMFORTABLE", "ID_DENSITY_SPACIOUS",
    "YumiInterfaceTextSize", "ID_TEXT_SCALE_COMPACT", "ID_TEXT_SCALE_DEFAULT",
    "ID_TEXT_SCALE_LARGE", "YumiAvatarShape", "ID_AVATAR_DEFAULT",
    "ID_AVATAR_CIRCLE", "ID_AVATAR_SOFT_SQUARE",
]
assert [header or row for header, row in groups] == expected
for prefix, destination in (
    ("reduced motion", "asCheck(ID_REDUCED_MOTION,"),
    ("density spacing", "radioStyle(ID_DENSITY_COMPACT,"),
    ("text size", "radioStyle(ID_TEXT_SCALE_COMPACT,"),
    ("avatar shape", "radioStyle(ID_AVATAR_DEFAULT,"),
):
    assert re.search(
        r'markSearchTarget\(items, "' + prefix
        + r'[^"]*"\);\s*items.add\((?:UItem\.)?' + re.escape(destination),
        section,
    ), destination
for locale in ("values", "values-ru", "values-uk"):
    strings = ET.parse(app / "res" / locale / "strings.xml")
    for key in ("YumiAvatarShape", "YumiChatListDensity"):
        label = strings.find(f"string[@name='{key}']")
        assert label is not None and label.text and label.text.strip(), (locale, key)
assert re.search(r"private static UItem radioStyle\([^)]*\) \{\s*return UItem\.asScalableRadio", text)
component = app / "java/org/telegram/ui/Components"
items = (component / "UItem.java").read_text()
assert "public boolean scalableRadio;" in items
assert "scalableRadio != item.scalableRadio" in items
adapter = (component / "UniversalAdapter.java").read_text()
assert re.search(r"DialogRadioCell radioCell = \(DialogRadioCell\) holder.itemView;\s*"
                 r"radioCell.setScalableText\(\(tide \|\| item.scalableRadio\) && TextUtils.isEmpty\(item.textValue\)\);\s*"
                 r"if \(radioCell.itemId == item.id\)", adapter)
assert "final boolean tide = shouldUseYumiTideControls(viewType);" in adapter
assert "return yumiTideControls != null && switch (viewType)" in adapter
print("PASS: custom-only settings groups, localized TIDE density heading, search, radio scoped rebind and stock default")
