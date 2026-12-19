"""Inject exact dashboard methods and localized Home labels into the API30 replay."""
from pathlib import Path
import json
import re
import sys
from xml.etree import ElementTree as ET

root = Path(sys.argv[1])
before = Path(sys.argv[2]).read_text()
template = Path(sys.argv[3]).read_text()
main = root / "TMessagesProj/src/main"
after = (main / "java/org/telegram/ui/YumiDashboard.java").read_text()

def method(lead):
    start = after.index(lead)
    stop = after.index("\n    }", start) + len("\n    }")
    return after[start:stop]

methods = "\n".join(method(x) for x in ("    private void paintQuietTarget(", "    private static void addQuietHorizontal("))
legacy = re.findall(r"^\s*release\.addView\((?:logo|info),.*;\s*$", before, re.M)
assert len(legacy) == 2
strings = []
for loc in ("values", "values-ru", "values-uk"):
    data = ET.parse(main / "res" / loc / "strings.xml").getroot()
    values = []
    for key in ("YumiUpdateCheckButton", "YumiSectionGhost", "YumiOff"):
        [node] = data.findall(f"string[@name='{key}']")
        values.append(json.dumps(node.text, ensure_ascii=False))
    strings.append('new String[]{"Yumigram v13.4.0",'+",".join(values)+"}")
print(template.replace("__QUIET_METHODS__", methods).replace("__OLD_RELEASE_LAYOUT__",
      "\n".join(x.strip() for x in legacy)).replace("__HOME_STRINGS__", ",\n".join(strings)))
