#!/usr/bin/env python3
"""Source-only host guard for the Ghost presentation and archive labels."""
import argparse
from pathlib import Path
import re
import xml.etree.ElementTree as ET

MAIN = Path("TMessagesProj/src/main")
UI = MAIN / "java/org/telegram/ui"


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    root = parser.parse_args().root

    def java(class_name):
        return (root / UI / (class_name + ".java")).read_text(encoding="utf-8")

    settings, home, dashboard, page, ghost = map(java, (
        "SettingsActivity", "YumiSettingsActivity", "YumiDashboard", "YumiSettingsPage",
        "YumiGhostSettingsActivity",
    ))
    failures = []

    def check(label, *conditions):
        passed = all(conditions)
        print(("PASS " if passed else "FAIL ") + label)
        if not passed:
            failures.append(label)

    def navigation(source, case, destination):
        return re.search(
            rf"case {case}:\s*present(?:Setting)?Fragment\(new {destination}\([^)]*\)\);\s*break;",
            source,
        )

    check("Ghost opens from Telegram Settings and kept shortcuts",
          navigation(settings, "99", "YumiSettingsActivity"),
          navigation(home, "ID_MENU_GHOST", "YumiGhostSettingsActivity"),
          re.search(r"labels\s*=\s*\{R\.string\.YumiSectionGhost", dashboard),
          'prefs.getInt("shortcut" + i, i)' in dashboard,
          "owner.openShortcut(action, v)" in dashboard,
          re.search(r"case 0\s*->\s*presentFragment\(new YumiGhostSettingsActivity\(\)\);", home))
    check("Search lands on the existing native Ghost switch",
          re.search(r'case "privacy"\s*->\s*new YumiGhostSettingsActivity\(targetQuery\);', home),
          "searchItemIdForSetting(targetKey)" in home, "locateId(searchItemId)" in page,
          re.search(r'case "ghost_mode"\s*->\s*ID_GHOST_MODE;', ghost))
    check("One native master switch, without the duplicate preview action",
          len(re.findall(r"UItem\.asCheck\(ID_GHOST_MODE\b", ghost)) == 1,
          "GhostPreview" not in ghost,
          re.search(r"case ID_GHOST_MODE:\s*boolean ghost = !profile.active\(\);\s*"
                    r"profile.enable\(ghost, 0\);\s*updateList\(\);\s*break;", ghost))
    check("The shorter native switch label keeps the legacy localized search term",
          re.search(r"UItem\.asCheck\(ID_GHOST_MODE,\s*LocaleController\.getString"
                    r"\(R\.string\.YumiSectionGhost\)\)\s*\.setChecked\(ghostEnabled\),"
                    r"[^;]*?YumiLocale\.getString\(R\.string\.YumiGhostMode\)", ghost, re.S))
    check("Preset stays visible; choice is staged until Apply and not applied by Back",
          "YumiLocale.getString(R.string.YumiPrivacyProfile), name)" in ghost,
          re.search(r"case PROFILE:[\s\S]*?pendingProfile\[0\]\s*=\s*i\)"
                    r"[\s\S]*?R\.string\.Cancel\), null\)"
                    r"[\s\S]*?\.setPositiveButton\([^;]*?R\.string\.Apply\)"
                    r"[\s\S]*?profile\.preset\(", ghost),
          ghost.count("profile.preset(") == 1,
          not re.search(r"\b(?:onBackPressed|onBackButtonPressed)\s*\(", ghost))
    check("Archive remains a separate destination",
          navigation(home, "ID_ARCHIVE", "YumiDeletedArchiveActivity"),
          navigation(ghost, "ID_DELETED_ARCHIVE", "YumiDeletedArchiveActivity"))

    keys = ("YumiAntiDelete", "YumiDeletedRetention", "YumiDays")
    check("Archive controls use their packed-string resolver",
          *(re.search(rf"\bLocaleController\.getString\(R\.string\.{key}\)", ghost)
            for key in keys))
    for locale in ("values", "values-ru", "values-uk"):
        tree = ET.parse(root / MAIN / "res" / locale / "strings.xml")
        labels = []
        for key in keys[:2]:
            matches = tree.findall(f"./string[@name='{key}']")
            labels.append("".join(matches[0].itertext()).strip().casefold() if len(matches) == 1 else "")
        check(f"{locale}: nonempty, distinct archive switch and retention labels",
              all(labels), labels[0] != labels[1])
    return bool(failures)


if __name__ == "__main__":
    raise SystemExit(main())
