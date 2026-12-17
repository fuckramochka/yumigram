#!/usr/bin/env python3
"""Read basic PNG structure, or select app-only diagnostic headers from a fresh emulator."""
import binascii
import re
import struct
import sys
from xml.etree import ElementTree
from pathlib import Path


def inspect_png(data):
    if not data.startswith(b"\x89PNG\r\n\x1a\n"):
        raise ValueError("not a PNG")
    pos = 8
    width = height = 0
    compressed = 0
    while pos + 12 <= len(data):
        size = int.from_bytes(data[pos:pos + 4], "big")
        typ = data[pos + 4:pos + 8]
        body = data[pos + 8:pos + 8 + size]
        end = pos + 12 + size
        if end > len(data) or binascii.crc32(typ + body) & 0xffffffff != int.from_bytes(data[end-4:end], "big"):
            raise ValueError("invalid PNG chunk or CRC")
        if typ == b"IHDR" and pos == 8 and size == 13:
            width, height = struct.unpack(">II", body[:8])
        if typ == b"IDAT":
            compressed += len(body)
        if typ == b"IEND":
            if pos + 12 != len(data) or not (32 <= width <= 16384 and 32 <= height <= 16384) or compressed == 0:
                raise ValueError("incomplete screenshot")
            return width, height
        pos = end
    raise ValueError("truncated PNG")


def app_crash_headers(text, package):
    # Capture the reason type only, not stack bodies, app values, URLs or account data.
    lines = text.splitlines()
    package_line = re.compile(r"\bProcess: " + re.escape(package) + r"(?::[A-Za-z0-9_.-]+)?(?:,|\s|$)")
    native_line = re.compile(r">>> " + re.escape(package) + r"(?::[A-Za-z0-9_.-]+)? <<<")
    result = []
    for index, line in enumerate(lines):
        if package_line.search(line):
            reason = "Java crash"
            for following in lines[index+1:index+10]:
                match = re.search(r"\b([A-Za-z0-9_$.]+(?:Exception|Error))\b", following)
                if match:
                    reason = match.group(1)
                    break
            result.append(f"{package}: {reason}")
        if native_line.search(line):
            result.append(f"{package}: native process crash")
    return result


def summarize_ui(data, package):
    if len(data) > 2 * 1024 * 1024 or b"<!DOCTYPE" in data.upper():
        raise ValueError("unexpected UI XML")
    root = ElementTree.fromstring(data)
    own = [n for n in root.iter("node") if n.get("package") == package]
    def interactive(n):
        # A splash FrameLayout can be focusable while the process is still drawing.
        # An actual UI action must be available on an enabled, visible node.
        if n.get("enabled") == "false" or n.get("visible-to-user") == "false":
            return False
        if "bounds" in n.attrib:
            match = re.fullmatch(r"\[(-?\d+),(-?\d+)\]\[(-?\d+),(-?\d+)\]", n.get("bounds"))
            if not match:
                return False
            left, top, right, bottom = map(int, match.groups())
            if right <= max(0, left) or bottom <= max(0, top):
                return False
        return any(n.get(flag) == "true" for flag in
                   ("clickable", "long-clickable", "checkable", "editable", "scrollable")) or (
                       n.get("focusable") == "true" and n.get("class", "").endswith("EditText"))
    actionable = [n for n in own if interactive(n)]
    if not own or not actionable:
        raise ValueError("no app-owned interactive node; inspect the screenshot before calling this an interactive launch")
    return len(own), len(actionable)


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit("usage: capture.py png <file> | crash <package> | ui <package>")
    if sys.argv[1] == "png":
        source = Path(sys.argv[2])
        if source.stat().st_size > 64 * 1024 * 1024:
            raise SystemExit("screenshot unexpectedly large")
        w, h = inspect_png(source.read_bytes())
        print(f"Validated PNG {w}x{h}")
    elif sys.argv[1] == "crash":
        for line in app_crash_headers(sys.stdin.read(), sys.argv[2]):
            print(line)
    elif sys.argv[1] == "ui":
        owned, actionable = summarize_ui(sys.stdin.buffer.read(2 * 1024 * 1024 + 1), sys.argv[2])
        print(f"app-owned nodes: {owned}; interactive: {actionable}")
    else:
        raise SystemExit("unknown mode")
