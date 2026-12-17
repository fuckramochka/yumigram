#!/usr/bin/env python3
"""Catch stray top-level resource text (legal XML, but rejected by AAPT2)."""
from pathlib import Path
from xml.etree import ElementTree as ET

ROOT = Path(__file__).resolve().parents[1] / "TMessagesProj/src/main/res"
LOCALES = ("values", "values-ru", "values-uk")


def violations(xml: bytes) -> list[str]:
    parser = ET.XMLParser(target=ET.TreeBuilder(insert_comments=True, insert_pis=True))
    root = ET.fromstring(xml, parser=parser)
    if root.tag != "resources":
        return ["expected <resources> as the root element"]

    problems = []

    def check(text, where):
        if text and text.strip():
            problems.append(f"{where}: unexpected text {text.strip()[:120]!r}")

    check(root.text, "before first resource")
    for item in root:
        if isinstance(item.tag, str):
            name = item.get("name")
            where = f"after <{item.tag}> {name!r}" if name else f"after <{item.tag}>"
        else:
            where = "after XML comment/instruction"
        check(item.tail, where)
    return problems


def check_fixtures():
    old = br'<resources><string name="StoragePathFreeExternal">%1$s free, slow speed</string>\</resources>'
    good = old.replace(b"</string>\\", b"</string>")
    cases = (
        (old, ["after <string> 'StoragePathFreeExternal': unexpected text '\\\\'"]),
        (good, []),
        (b"<resources>bad<string name='label'>Inside <b>bold</b> text</string></resources>",
         ["before first resource: unexpected text 'bad'"]),
        (b"<resources>\n <!-- text is fine here -->\n <string name='label'>Inside <b>bold</b> text</string>\n</resources>", []),
        (b"<resources><!-- ignored -->bad<string name='label'>fine</string></resources>",
         ["after XML comment/instruction: unexpected text 'bad'"]),
    )
    for xml, expected in cases:
        actual = violations(xml)
        if actual != expected:
            raise AssertionError(f"resource text fixture: expected {expected!r}, got {actual!r}")


if __name__ == "__main__":
    check_fixtures()
    failures = []
    for loc in LOCALES:
        path = ROOT / loc / "strings.xml"
        try:
            failures.extend(f"{loc}/strings.xml: {m}" for m in violations(path.read_bytes()))
        except (OSError, ET.ParseError) as exc:
            failures.append(f"{loc}/strings.xml: {exc}")
    if failures:
        raise SystemExit("\n".join(failures))
    print(f"Resource text: {len(LOCALES)} locales and root-text/comment/tail regressions passed")
