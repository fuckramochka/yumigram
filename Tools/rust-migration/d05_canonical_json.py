#!/usr/bin/env python3
"""D05 canonical JSON encoder for synthetic parity receipts.

This module is intentionally independent of application code. It implements
the byte rules in docs/rust-migration/d05-canonical-output-encoding.md; it
does not establish Java/Rust parity or validate a particular D05 object schema.
"""

from __future__ import annotations

import argparse
import hashlib
import json
from pathlib import Path
import sys
from typing import Any


class CanonicalJsonError(ValueError):
    """Input cannot be represented by the D05 canonical JSON profile."""


def _string(value: str) -> str:
    out = ['"']
    for char in value:
        codepoint = ord(char)
        if 0xD800 <= codepoint <= 0xDFFF:
            raise CanonicalJsonError("unpaired UTF-16 surrogate is not a Unicode scalar")
        if char == '"':
            out.append('\\"')
        elif char == "\\":
            out.append("\\\\")
        elif codepoint <= 0x1F:
            out.append(f"\\u{codepoint:04x}")
        else:
            out.append(char)
    out.append('"')
    return "".join(out)


def _encode(value: Any) -> str:
    if value is None:
        return "null"
    if value is True:
        return "true"
    if value is False:
        return "false"
    # bool is an int subclass in Python, so booleans must be handled first.
    if isinstance(value, int):
        return str(value)
    if isinstance(value, str):
        return _string(value)
    if isinstance(value, list):
        return "[" + ",".join(_encode(item) for item in value) + "]"
    if isinstance(value, dict):
        for key in value:
            if not isinstance(key, str):
                raise CanonicalJsonError("object keys must be strings")
            try:
                key.encode("ascii")
            except UnicodeEncodeError as error:
                raise CanonicalJsonError("object keys must be ASCII") from error
        keys = sorted(value, key=lambda key: key.encode("ascii"))
        return "{" + ",".join(_string(key) + ":" + _encode(value[key]) for key in keys) + "}"
    raise CanonicalJsonError(f"unsupported value type: {type(value).__name__}")


def canonical_bytes(value: Any) -> bytes:
    """Return canonical UTF-8 bytes (no BOM, whitespace, or trailing newline)."""
    try:
        return _encode(value).encode("utf-8", errors="strict")
    except UnicodeEncodeError as error:
        raise CanonicalJsonError("string contains invalid Unicode scalar data") from error


def canonical_sha256(value: Any) -> str:
    return hashlib.sha256(canonical_bytes(value)).hexdigest()


def _reject_constant(value: str) -> None:
    raise CanonicalJsonError(f"non-JSON numeric constant is forbidden: {value}")


def _unique_object(pairs: list[tuple[str, Any]]) -> dict[str, Any]:
    result: dict[str, Any] = {}
    for key, value in pairs:
        if key in result:
            raise CanonicalJsonError(f"duplicate object key: {key!r}")
        result[key] = value
    return result


def load_json_strict(data: str) -> Any:
    """Parse JSON while rejecting duplicate keys and nonstandard constants.

    Floating-point values parse but are rejected by ``canonical_bytes``.
    """
    try:
        return json.loads(
            data,
            object_pairs_hook=_unique_object,
            parse_constant=_reject_constant,
        )
    except (json.JSONDecodeError, UnicodeDecodeError) as error:
        raise CanonicalJsonError(f"invalid JSON: {error}") from error


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("input", type=Path, help="JSON file to canonicalize")
    parser.add_argument("--output", type=Path, help="optional path for canonical bytes")
    args = parser.parse_args()

    try:
        value = load_json_strict(args.input.read_text(encoding="utf-8"))
        payload = canonical_bytes(value)
    except (OSError, UnicodeError, CanonicalJsonError) as error:
        print(f"invalid canonical JSON input: {error}", file=sys.stderr)
        return 2
    if args.output:
        args.output.write_bytes(payload)
    print(f"sha256={hashlib.sha256(payload).hexdigest()}")
    print(f"bytes={len(payload)}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
