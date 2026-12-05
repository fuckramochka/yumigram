#!/usr/bin/env python3
"""Verify that every Java class referenced from the Python plugin SDK
exists in the app dex.

The SDK (plugins-pysdk/src) imports Java classes directly
(`from org.telegram.messenger import Utilities`) and reaches nested types
through attribute access (`Utilities.Callback3Return`,
`NotificationCenter.NotificationCenterDelegate`). R8 can strip classes that
only Python references, which used to surface one "no attribute/no module"
error per CI rebuild on the phone. This script enumerates ALL such
references up front and checks them against the dex files of a built APK,
so a missing class fails locally in seconds with the full list.

Usage:
    check_chaquopy_refs.py <apk> [sdk-src-dir]

Exit code 0 = all referenced app classes present, 1 = missing/bad usage.
Framework classes (java.*, android.*) are not in the app dex and are skipped.
"""

import ast
import io
import re
import sys
import tokenize
import zipfile
from pathlib import Path


def strip_comments(text: str) -> str:
    try:
        tokens = [
            tok for tok in tokenize.generate_tokens(io.StringIO(text).readline)
            if tok.type != tokenize.COMMENT
        ]
        return tokenize.untokenize(tokens)
    except (tokenize.TokenError, IndentationError, SyntaxError):
        return text

# Packages that live in the app dex (not in the Android framework bootclasspath).
APP_PREFIXES = (
    "com.exteragram.",
    "com.android.dx.",
    "com.chaquo.",
    "org.telegram.",
    "org.mvel2.",
    "de.robv.",
    "io.github.immat0x1.",
    "org.simplifiles.",
)


def is_app_class(fqcn: str) -> bool:
    return any(fqcn.startswith(p) for p in APP_PREFIXES)


def candidates(fqcn: str):
    """Yield dex descriptors for a dotted name, trying nested ($) variants."""
    parts = fqcn.split(".")
    yield "L" + "/".join(parts) + ";"
    # a.b.C.D -> La/b/C$D;  a.b.C.D.E -> La/b/C$D$E; etc. (only tail joins)
    for split in range(2, len(parts)):
        yield "L" + "/".join(parts[:split]) + "$" + "$".join(parts[split:]) + ";"


def collect_references(src_dir: Path):
    """Return (direct_classes, nested_refs) found in the SDK sources.

    direct_classes: set of fully-qualified class names from imports.
    nested_refs: dict local-name -> (fqcn, {attribute names}) for classes
        imported under a short name and then accessed like `Utilities.X`.
    """
    direct = set()
    nested = {}
    attr_use = re.compile(r"\b([A-Za-z_][A-Za-z_0-9]*)\.([A-Z][A-Za-z_0-9]*)")
    for py in sorted(src_dir.rglob("*.py")):
        try:
            tree = ast.parse(py.read_text(encoding="utf-8", errors="replace"), filename=str(py))
        except SyntaxError:
            continue
        local = {}
        for node in ast.walk(tree):
            if isinstance(node, ast.ImportFrom) and node.module:
                module = node.module
                for alias in node.names:
                    fqcn = f"{module}.{alias.name}"
                    direct.add(fqcn)
                    local[alias.asname or alias.name] = fqcn
            elif isinstance(node, ast.Import):
                for alias in node.names:
                    if is_app_class(alias.name + ".") or alias.name.startswith(APP_PREFIXES[:-1]):
                        direct.add(alias.name)
                    local[alias.asname or alias.name.split(".")[0]] = alias.name
        text = strip_comments(py.read_text(encoding="utf-8", errors="replace"))
        for name, attr in attr_use.findall(text):
            if name in local:
                nested.setdefault(local[name], set()).add(attr)
    return direct, nested


def dex_type_descriptors(data: bytes) -> set:
    """Parse real type_ids from a dex blob (substring search also matches
    mere string references to a stripped class, this does not)."""
    import struct

    if len(data) < 112 or data[:3] != b"dex":
        return set()
    string_ids_size, string_ids_off = struct.unpack_from("<II", data, 0x38)
    type_ids_size, type_ids_off = struct.unpack_from("<II", data, 0x40)
    strings = []
    for i in range(string_ids_size):
        (off,) = struct.unpack_from("<I", data, string_ids_off + i * 4)
        # uleb128 length, then MUTF-8 bytes
        pos = off
        while data[pos] & 0x80:
            pos += 1
        pos += 1
        end = data.index(b"\x00", pos)
        strings.append(data[pos:end].decode("utf-8", "replace"))
    out = set()
    for i in range(type_ids_size):
        (idx,) = struct.unpack_from("<I", data, type_ids_off + i * 4)
        if idx < len(strings):
            out.add(strings[idx])
    return out


def main() -> int:
    if len(sys.argv) < 2:
        print(__doc__, file=sys.stderr)
        return 2
    apk = Path(sys.argv[1])
    src_dir = Path(sys.argv[2]) if len(sys.argv) > 2 else Path("plugins-pysdk/src")
    if not apk.is_file():
        print(f"APK not found: {apk}", file=sys.stderr)
        return 2

    with zipfile.ZipFile(apk) as z:
        dex_names = [n for n in z.namelist() if n.endswith(".dex")]
        types = set()
        for n in dex_names:
            types |= dex_type_descriptors(z.read(n))
    if not dex_names:
        print(f"No dex files in {apk}", file=sys.stderr)
        return 2

    def present(fqcn: str) -> bool:
        return any(desc in types for desc in candidates(fqcn))

    direct, nested = collect_references(src_dir)
    missing = []
    checked = 0
    for fqcn in sorted(direct):
        if not is_app_class(fqcn):
            continue
        checked += 1
        if not present(fqcn):
            missing.append(fqcn)
    for base, attrs in sorted(nested.items()):
        if not is_app_class(base):
            continue
        for attr in sorted(attrs):
            # UPPER_SNAKE names are static fields/constants (TypeId.INT,
            # Comparison.EQ, BuildVars.BUILD_VERSION, ...INSTANCE), not classes.
            if re.fullmatch(r"[A-Z][A-Z0-9_]*", attr):
                continue
            fqcn = f"{base}.{attr}"
            checked += 1
            if not present(fqcn):
                missing.append(fqcn)

    if missing:
        print(f"MISSING {len(missing)} of {checked} referenced app classes in {apk.name}:")
        for fqcn in missing:
            print(f"  {fqcn}")
        return 1
    print(f"OK: all {checked} referenced app classes present in {apk.name} ({len(dex_names)} dex files).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
