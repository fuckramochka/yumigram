#!/usr/bin/env python3
"""Verify that every Java class referenced from the Python plugin SDK
exists in the app dex.

The SDK imports Java classes directly, resolves classes by name with jclass
and accesses nested types. R8 can strip classes that only Python references.
Check static SDK references against class definitions in the dex files of
a built APK.

Usage:
    check_chaquopy_refs.py <apk> [sdk-src-dir]

Exit code 0 = all referenced app classes present, 1 = missing/bad usage.
Framework classes (java.*, android.*) are not in the app dex and are skipped.
"""

import ast
import io
import re
import struct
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

    direct_classes: set of fully-qualified class names from imports and literal jclass calls.
    nested_refs: dict local-name -> (fqcn, {attribute names}) for classes
        imported under a short name and then accessed like `Utilities.X`.
    """
    direct = set()
    nested = {}
    attr_use = re.compile(r"\b([A-Za-z_][A-Za-z_0-9]*)\.([A-Z][A-Za-z_0-9]*)")
    for py in sorted(src_dir.rglob("*.py")):
        source = py.read_text(encoding="utf-8", errors="replace")
        try:
            tree = ast.parse(source, filename=str(py))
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
            elif (isinstance(node, ast.Call) and isinstance(node.func, ast.Name)
                  and node.func.id == "jclass" and node.args
                  and isinstance(node.args[0], ast.Constant)
                  and isinstance(node.args[0].value, str)):
                direct.add(node.args[0].value)
            elif isinstance(node, ast.Import):
                for alias in node.names:
                    if is_app_class(alias.name + ".") or alias.name.startswith(APP_PREFIXES[:-1]):
                        direct.add(alias.name)
                    local[alias.asname or alias.name.split(".")[0]] = alias.name
        text = strip_comments(source)
        for name, attr in attr_use.findall(text):
            if name in local:
                nested.setdefault(local[name], set()).add(attr)
    return direct, nested


def dex_class_descriptors(data: bytes) -> set[str]:
    """Read class definitions. A type ID alone can refer to an absent class."""

    if data[:3] != b"dex":
        raise ValueError("missing dex magic")
    if len(data) < 112:
        raise ValueError(f"truncated dex header ({len(data)} bytes)")
    if data[3:4] != b"\n" or len(data) < 8 or not data[4:7].isdigit() or data[7] != 0:
        raise ValueError("invalid dex magic/version")
    file_size, header_size, endian_tag = struct.unpack_from("<III", data, 0x20)
    if file_size != len(data):
        raise ValueError(f"dex file_size {file_size} does not match payload size {len(data)}")
    if header_size != 112:
        raise ValueError(f"unsupported dex header size {header_size}")
    if endian_tag != 0x12345678:
        raise ValueError(f"unsupported dex endian tag 0x{endian_tag:08x}")
    string_ids_size, string_ids_off = struct.unpack_from("<II", data, 0x38)
    type_ids_size, type_ids_off = struct.unpack_from("<II", data, 0x40)
    class_defs_size, class_defs_off = struct.unpack_from("<II", data, 0x60)

    def check_table(label: str, size: int, offset: int, width: int) -> None:
        if size == 0:
            return
        if offset < 112 or offset > len(data) or size > (len(data) - offset) // width:
            raise ValueError(f"invalid {label} table bounds (size={size}, offset={offset})")

    check_table("string_ids", string_ids_size, string_ids_off, 4)
    check_table("type_ids", type_ids_size, type_ids_off, 4)
    check_table("class_defs", class_defs_size, class_defs_off, 32)
    strings = []
    for i in range(string_ids_size):
        (off,) = struct.unpack_from("<I", data, string_ids_off + i * 4)
        # uleb128 length, then MUTF-8 bytes
        if off >= len(data):
            raise ValueError(f"string_data item {i} offset is outside dex")
        pos = off
        for _ in range(5):
            if pos >= len(data):
                raise ValueError(f"unterminated string length at item {i}")
            more = data[pos] & 0x80
            pos += 1
            if not more:
                break
        else:
            raise ValueError(f"oversized string length at item {i}")
        end = data.find(b"\x00", pos)
        if end < 0:
            raise ValueError(f"unterminated string data at item {i}")
        strings.append(data[pos:end].decode("utf-8", "replace"))
    out = set()
    for i in range(class_defs_size):
        (type_idx,) = struct.unpack_from("<I", data, class_defs_off + i * 32)
        if type_idx >= type_ids_size:
            raise ValueError(f"class_def {i} type_idx {type_idx} is outside type_ids")
        (string_idx,) = struct.unpack_from("<I", data, type_ids_off + type_idx * 4)
        if string_idx >= len(strings):
            raise ValueError(f"class_def {i} descriptor_idx {string_idx} is outside string_ids")
        out.add(strings[string_idx])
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
        dex_names = [name for name in z.namelist() if re.fullmatch(r"classes[0-9]*\.dex", name)]
        types = set()
        for n in dex_names:
            try:
                types |= dex_class_descriptors(z.read(n))
            except (ValueError, struct.error) as exc:
                print(f"Invalid dex file {n} in {apk}: {exc}", file=sys.stderr)
                return 2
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
