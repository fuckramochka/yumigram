#!/usr/bin/env python3
"""Verify the exact native crash report resource contract without reading crash data.

Set YUMI_AAPT2 and YUMI_ANDROID_JAR to additionally compile/link the real scoped
resources with the Android SDK. The rest of the legacy resource table is not
modified or attributed to this report.
"""
import os
from pathlib import Path
import re
import subprocess
import tempfile
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parents[2]
res = root / "TMessagesProj/src/main/res"
plain = {
    "Report", "Consent", "Read", "Reading", "NoRecord", "Unavailable",
    "Unsupported", "Oversize", "Malformed", "Ambiguous", "BuildWarning",
    "Preview", "NoFrames", "NoTrace", "Unmatched", "Limited", "Save",
}
formats = {"Date": 1, "Signal": 2, "Frame": 3}
expected = {"YumiNativeCrash" + k for k in plain | formats.keys()}
all_values = {}
for locale in ("values", "values-uk", "values-ru", "values-de"):
    table = ET.parse(res / locale / "strings.xml").getroot()
    entries = [e for e in table.findall("string") if e.get("name", "").startswith("YumiNativeCrash")]
    assert len(entries) == len(expected), (locale, len(entries))
    assert {e.get("name") for e in entries} == expected, locale
    all_values[locale] = entries
    for e in entries:
        key = e.get("name").removeprefix("YumiNativeCrash")
        assert e.text and e.text.strip() == e.text and not list(e), (locale, key)
        assert not e.get("formatted"), (locale, key)
        count = formats.get(key, 0)
        assert sorted(re.findall(r"%([1-9][0-9]*)\$s", e.text)) == [
            str(i) for i in range(1, count + 1)
        ], (locale, key)
        assert "%" not in re.sub(r"%[1-9][0-9]*\$s", "", e.text), (locale, key)
        assert not any(c in e.text for c in ("\n", "\r", "\t")), (locale, key)
    for e in entries:
        assert e.text != e.get("name"), (locale, e.get("name"))

# Verify the argument values are rendered exactly and in order by Java's
# positional string formatter, including unavailable strings and relative PC.
with tempfile.TemporaryDirectory(prefix="native-crash-locales-") as tmp:
    tmp = Path(tmp)
    import json
    lines = ["import java.util.Locale;", "public class Locales {",
             "public static void main(String[] args) {", "int checked = 0;"]
    for entries in all_values.values():
        for e in entries:
            key = e.get("name").removeprefix("YumiNativeCrash")
            count = formats.get(key, 0)
            if count:
                args = ", ".join(json.dumps("[" + str(i) + "]") for i in range(1, count + 1))
                rendered = e.text
                for i in range(1, count + 1):
                    rendered = rendered.replace(f"%{i}$s", f"[{i}]")
                lines += [
                    "if (!String.format(Locale.ROOT, " + json.dumps(e.text, ensure_ascii=False) +
                    ", " + args + ").equals(" + json.dumps(rendered, ensure_ascii=False) +
                    ")) throw new AssertionError();",
                    "checked++;",
                ]
    lines += ['System.out.println(checked + " Java formatter checks passed");', "}}"]
    (tmp / "Locales.java").write_text("\n".join(lines), encoding="utf-8")
    subprocess.run([os.environ.get("JAVAC", "javac"), "-encoding", "UTF-8", str(tmp / "Locales.java")], check=True)
    subprocess.run([os.environ.get("JAVA", "java"), "-cp", str(tmp), "Locales"], check=True)
    aapt2 = os.environ.get("YUMI_AAPT2")
    android_jar = os.environ.get("YUMI_ANDROID_JAR")
    if aapt2 and android_jar:
        flat = tmp / "flat"
        flat.mkdir()
        for locale, entries in all_values.items():
            dest = tmp / "res" / locale
            dest.mkdir(parents=True)
            xml = ET.Element("resources")
            xml.extend(entries)
            ET.ElementTree(xml).write(dest / "native_crash.xml", encoding="utf-8", xml_declaration=True)
            subprocess.run([aapt2, "compile", str(dest / "native_crash.xml"), "-o", str(flat)], check=True)
        manifest = tmp / "AndroidManifest.xml"
        manifest.write_text('<manifest package="org.telegram.localeprobe" '
                            'xmlns:android="http://schemas.android.com/apk/res/android">'
                            '<uses-sdk android:minSdkVersion="23"/></manifest>')
        subprocess.run([aapt2, "link", "-I", android_jar, "--manifest", str(manifest),
                        "-o", str(tmp / "locales.apk")] +
                       [str(p) for p in sorted(flat.glob("*.flat"))], check=True)
        print("Android AAPT2 compile/link passed for all four scoped locale resources")
    else:
        print("Android AAPT2 compile/link not run (SDK paths not configured)")
print(f"{len(expected)} exact keys × {len(all_values)} locales = {len(expected)*len(all_values)} resource checks passed")
