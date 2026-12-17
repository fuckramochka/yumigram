#!/usr/bin/env python3
"""Audit the Yumigram picker/badge wave without touching unrelated translations."""
from collections import Counter, defaultdict
from pathlib import Path
import re
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
MODULES = ("TMessagesProj", "TMessagesProj_AppStandalone")
CONFIGS = ("values", "values-ru", "values-uk")
INPUTS = ("strings.xml", "plugin_strings.xml", "yumigram_badges.xml")
PLURAL_SUFFIXES = {"zero", "one", "two", "few", "many", "other"}
ID_EXCLUSIONS = {"AppName", "AppNameBeta"}
KEYS = {
    "YumiApplyInterfaceStyle", "YumiApplyNamedInterfaceStyle", "YumiDiscardInterfaceSelection",
    "YumiStageInterfaceSelection", "YumiStyleActive", "YumiStylePreview",
    "YumiStylePreviewChat", "YumiStylePreviewMessage", "YumiStylePreviewProfileName",
    "YumiStylePreviewSelected", "YumiStyleApplyBeforeCustomizing",
    "YumiStylePreviewStructureFloating", "YumiStylePreviewStructureSpaces",
    "YumiStylePreviewStructureStructured", "YumiStylePreviewStructureTelegram",
    "YumiMusicFavoritesAdded", "YumiMusicFavoritesRemoved", "YumiMusicFavoritesSaveFailed",
    "YumigramBadgeAboutAction", "YumigramBadgeExampleName", "YumigramBadgeInlineLabel",
    "YumigramBadgeReplayAction",
    "YumiQueueMoveUp", "YumiQueueMoveDown", "YumiQueueRemoveTrack",
}
PATTERN = re.compile(r"%(?:[%n]|(?:([1-9][0-9]*)\$)?([a-zA-Z]))")


def require(condition, message):
    if not condition:
        raise AssertionError(message)


def signature(text):
    arguments = Counter()
    cursor = 0
    while (start := text.find("%", cursor)) != -1:
        part = PATTERN.match(text, start)
        require(part is not None, f"invalid percent token: {text!r}")
        if part.group(2):
            arguments[(part.group(1), part.group(2))] += 1
        cursor = part.end()
    return arguments


def java_hash(name):
    value = 0
    data = name.encode("utf-16-be")
    for i in range(0, len(data), 2):
        value = (value * 31 + int.from_bytes(data[i:i + 2], "big")) & 0xFFFFFFFF
    return value


def scopes():
    source = ROOT / "buildSrc/src/main/kotlin/org/telegram/plugin/TelegramBuildAppPlugin.kt"
    code = source.read_text(encoding="utf-8")
    for prefix in ("", "values-*/"):
        for name in INPUTS:
            require(code.count(f'"{prefix}{name}"') == 2,
                    f"{prefix}{name} must be collected for both library and app")
    for module in MODULES:
        yield ROOT / module / "src/main/res"


def definitions(root, config):
    for file in sorted((root / config).glob("*.xml")):
        document = ET.parse(file).getroot()
        for child in document:
            if child.get("name") in KEYS:
                yield file, child


def sources(root):
    for folder in sorted(root.glob("values*")):
        for name in INPUTS:
            file = folder / name
            if file.is_file():
                yield file


def audit():
    roots = tuple(scopes())
    wildcard_names = set()
    format_example = Counter({("1", "s"): 1})
    for config in CONFIGS:
        hits = defaultdict(list)
        for root in roots:
            for file, child in definitions(root, config):
                hits[child.get("name")].append((file, child))
        for key in sorted(KEYS):
            require(len(hits[key]) == 1,
                    f"{config}: {key} must have one declaration, found {len(hits[key])}")
            file, child = hits[key][0]
            require(file.name in INPUTS and child.tag == "string",
                    f"{config}: {key} does not feed the generated localization hash table")
            text = child.text or ""
            require(text.strip() and not list(child) and not re.search(r"</?[a-z][^>]*>", text, re.I),
                    f"{config}: {key} is not a plain non-empty label")
            expected = format_example if key == "YumiApplyNamedInterfaceStyle" else Counter()
            require(signature(text) == expected, f"{config}: {key} format arguments do not match {expected}")
        print(f"{config}: {len(hits)} unique loaded string definitions, plain labels and format contracts checked")

    for root in roots:
        for file in sources(root):
            wildcard_names.update(e.attrib["name"] for e in ET.parse(file).getroot().findall("string"))
    wildcard_names.update(name.rsplit("_", 1)[0] for name in tuple(wildcard_names)
                          if name.rsplit("_", 1)[-1] in PLURAL_SUFFIXES)
    stable_names = sorted(wildcard_names - ID_EXCLUSIONS)
    require(len(stable_names) <= 65536, "Standalone stable resource ID range exhausted")
    reverse = defaultdict(list)
    for name in stable_names:
        reverse[java_hash(name)].append(name)
    for key in sorted(KEYS):
        require(java_hash(key) and reverse[java_hash(key)] == [key],
                f"generated localization hash collision or absent key: {key}")
    print(f"Standalone stable-ID projection: {len(stable_names)} names; {len(KEYS)} audited hashes unique")


if __name__ == "__main__":
    audit()
